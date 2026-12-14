#include <jni.h>
#include <libretro.h>
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <vector>

namespace {
constexpr unsigned W=240,H=160;
bool loaded=false;
uint16_t keys=0;
uint16_t pixels[W*H]{};
int16_t audio[8192]{};
size_t audioSamples=0;
retro_pixel_format pixelFormat=RETRO_PIXEL_FORMAT_RGB565;

bool environment(unsigned cmd,void* data){
    switch(cmd){
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            auto f=*static_cast<retro_pixel_format*>(data);
            if(f!=RETRO_PIXEL_FORMAT_RGB565)return false;
            pixelFormat=f;return true;
        }
        case RETRO_ENVIRONMENT_GET_CAN_DUPE: *static_cast<bool*>(data)=true;return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: *static_cast<bool*>(data)=false;return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: static_cast<retro_variable*>(data)->value=nullptr;return false;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: *static_cast<const char**>(data)=nullptr;return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: *static_cast<unsigned*>(data)=0;return true;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS: return true;
        default: return false;
    }
}
void video(const void* data,unsigned w,unsigned h,size_t pitch){
    if(!data||w!=W||h!=H||pitch<W*2||pixelFormat!=RETRO_PIXEL_FORMAT_RGB565)return;
    for(unsigned y=0;y<H;++y)std::memcpy(pixels+y*W,static_cast<const uint8_t*>(data)+y*pitch,W*2);
}
size_t audioBatch(const int16_t* data,size_t frames){
    if(!data)return 0;
    size_t n=std::min(frames,(sizeof(audio)/sizeof(audio[0])-audioSamples)/2);
    std::memcpy(audio+audioSamples,data,n*4);audioSamples+=n*2;return frames;
}
void audioOne(int16_t l,int16_t r){const int16_t pair[2]={l,r};audioBatch(pair,1);}
void poll(){}
int16_t input(unsigned port,unsigned device,unsigned index,unsigned id){
    if(port||index||device!=RETRO_DEVICE_JOYPAD)return 0;
    if(id==RETRO_DEVICE_ID_JOYPAD_MASK)return static_cast<int16_t>(keys);
    return id<16?((keys>>id)&1):0;
}
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeLoad(JNIEnv* env,jclass,jbyteArray rom,jbyteArray save){
    if(loaded||!rom)return JNI_FALSE;
    jsize n=env->GetArrayLength(rom);if(n<192||n>32*1024*1024)return JNI_FALSE;
    auto* bytes=env->GetByteArrayElements(rom,nullptr);if(!bytes)return JNI_FALSE;
    if(static_cast<uint8_t>(bytes[0xb2])!=0x96){env->ReleaseByteArrayElements(rom,bytes,JNI_ABORT);return JNI_FALSE;}
    retro_set_environment(environment);retro_set_video_refresh(video);retro_set_audio_sample(audioOne);
    retro_set_audio_sample_batch(audioBatch);retro_set_input_poll(poll);retro_set_input_state(input);
    retro_init();
    retro_game_info info{};info.path="game.gba";info.data=bytes;info.size=static_cast<size_t>(n);
    bool ok=retro_load_game(&info);env->ReleaseByteArrayElements(rom,bytes,JNI_ABORT);
    if(!ok){retro_deinit();return JNI_FALSE;}
    loaded=true;keys=0;std::memset(pixels,0,sizeof(pixels));
    if(save){
        void* ptr=retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
        size_t size=retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
        jsize sn=env->GetArrayLength(save);
        if(ptr&&sn>0&&static_cast<size_t>(sn)<=size&&size<=128*1024)
            env->GetByteArrayRegion(save,0,sn,static_cast<jbyte*>(ptr));
    }
    return JNI_TRUE;
}
extern "C" JNIEXPORT jdouble JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeFps(JNIEnv*,jclass){
    if(!loaded)return 0;retro_system_av_info info{};retro_get_system_av_info(&info);return info.timing.fps;
}
extern "C" JNIEXPORT jint JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeSampleRate(JNIEnv*,jclass){
    if(!loaded)return 0;retro_system_av_info info{};retro_get_system_av_info(&info);return static_cast<jint>(info.timing.sample_rate);
}
extern "C" JNIEXPORT jint JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeStep(JNIEnv* env,jclass,jint buttons,jobject image,jobject samples){
    if(!loaded)return -1;
    auto* dst=env->GetDirectBufferAddress(image);auto* pcm=env->GetDirectBufferAddress(samples);
    if(!dst||!pcm||env->GetDirectBufferCapacity(image)<static_cast<jlong>(sizeof(pixels))||env->GetDirectBufferCapacity(samples)<static_cast<jlong>(sizeof(audio)))return -1;
    keys=static_cast<uint16_t>(buttons);audioSamples=0;retro_run();
    std::memcpy(dst,pixels,sizeof(pixels));std::memcpy(pcm,audio,audioSamples*2);
    return static_cast<jint>(audioSamples*2);
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeSave(JNIEnv* env,jclass){
    if(!loaded)return nullptr;
    auto* ptr=retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    size_t n=retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if(!ptr||!n||n>128*1024)return nullptr;
    jbyteArray result=env->NewByteArray(static_cast<jsize>(n));
    if(result)env->SetByteArrayRegion(result,0,static_cast<jsize>(n),static_cast<jbyte*>(ptr));
    return result;
}
extern "C" JNIEXPORT void JNICALL
Java_com_oldgameplayers_nativealpha_MainActivity_nativeClose(JNIEnv*,jclass){
    if(loaded){retro_unload_game();retro_deinit();loaded=false;}
}
