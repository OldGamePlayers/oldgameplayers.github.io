# OldGamePlayers 1.1 alpha01 — Android

APK de test basé sur une Activity Android et WebView, avec l'interface Web 1.0 embarquée localement par Gradle (pas de réécriture native des émulateurs). Application séparée : com.oldgameplayers.app.alpha. Elle ne remplace ni l'ancien APK ni la version iPhone.

## Build
JDK 17, SDK 35, Gradle 8.9, Android Gradle Plugin 8.7.3.
Depuis android/: gradle :app:assembleDebug
Le workflow GitHub Actions produit un ZIP contenant l'APK debug et son SHA-256. Aucune clé de production dans le dépôt. La signature debug des builds CI peut varier : ne pas désinstaller une ancienne app contenant des sauvegardes.

## Périmètre
- Android 8+ et WebView à jour ; téléphone/tablette, launcher TV, sélection de ROM via Documents Android.
- Navigation télécommande dans la bibliothèque ; jeu via contrôleur physique, compatibilité à tester.
- Les données IndexedDB sont isolées dans l'app. Importer à nouveau les ROMs et les sauvegardes exportées depuis l'ancienne app ou le Web.
- Les moteurs compatibles se chargent en ligne depuis EmulatorJS. L'interface est embarquée ; le jeu hors connexion n'est pas garanti dans cette alpha.
- PSP désactivée sur cette alpha (isolation/threads à valider). Google Drive désactivé dans l'APK : OAuth embarqué non adapté, intégration native à faire.
- Exports locaux via le sélecteur de destination Android, jusqu'à 128 Mio (sur WebView compatible).
- Google TV : présence dans le launcher et focus D-pad prévus ; aucune certification Google Play ni test sur téléviseur.
- Aucun jeu ni BIOS distribué.

## Validation
Compiler et installer sur Android puis vérifier ROM GBA, sauvegardes, export/import, rotation, manette Bluetooth, navigation TV, retour et relance. Ne déclarer une compatibilité qu'après essais.
