# OldGamePlayers — 1.0.2

Old games. New experience. Lecteur rétro Web/PWA indépendant, sans ROM distribuée.

## Installation PWA

Lien public : https://oldgameplayers.github.io/

- iPhone/iPad : Safari → Partager → Sur l’écran d’accueil.
- Android : Chrome → Installer l’application (ou Ajouter à l’écran d’accueil).
- Windows/macOS : Chrome ou Edge → Installer si proposé par le navigateur.
- Les télévisions dépendent de la compatibilité de leur navigateur ; aucune installation TV n’est garantie.
- Version 1.0.1 : icônes PNG, icône maskable, bouton Installer, partage du lien. L’identifiant PWA, l’origine, les moteurs et le stockage des jeux restent inchangés. Aucun jeu ni BIOS propriétaire fourni.

## Version 1.0.2

[Nouveautés](https://oldgameplayers.github.io/nouveautes.html) · [Mentions légales et contact](https://oldgameplayers.github.io/mentions-legales.html) · [Confidentialité](https://oldgameplayers.github.io/privacy.html)

Les pages d’information sont incluses dans le cache de l’interface. Les erreurs de connexion Drive donnent accès à une aide et la vérification du compte peut être relancée après un échec. Aucun changement de format de stockage. La disponibilité pour les comptes Google externes reste à vérifier.

## État de la version

Première version publique 1.0 Web/PWA, suite au retour favorable du propriétaire sur la RC1 le 14 décembre 2026. Les moteurs et formats de stockage sont inchangés. Le détail des essais matériels n'a pas été consigné individuellement ; la liste ci-dessous reste une matrice de validation et ne constitue pas une certification.

## Audit de code

- Syntaxe JavaScript des trois pages principales et du service worker vérifiée.
- Stockage IndexedDB existant, sans changement de schéma ni d'identifiants ROM.
- Sauvegardes : remplacement et copie précédente atomiques, refus d'écriture sur version concurrente, récupération depuis Fichiers et récupération dans le lecteur.
- Cloud : intégrité SHA-256, confirmation avant remplacement, copie locale et transaction atomique déjà présentes. Connexion réelle non testée.
- Cache moteur distinct des jeux et sauvegardes. Test réel hors connexion restant.
- Noms et étiquettes : calcul local, images personnelles conservées.

## Matrice de validation sur appareil

- [ ] Mise à jour depuis 0.9.6 sans perte de jeux, favoris, images ni sauvegardes.
- [ ] GBA : démarrage, sauvegarde dans le jeu, quitter/revenir, état instantané et récupération précédente.
- [ ] DS : mêmes vérifications, tactile et disposition des deux écrans.
- [ ] Autres consoles : démarrage, contrôles et sauvegardes sur appareil compatible.
- [ ] Mode avion après démarrage en ligne, puis nouvelle session hors connexion.
- [ ] Manette Bluetooth et commandes tactiles, rotation, retour à la bibliothèque.
- [ ] Google Drive : connexion, synchronisation, récupération sur une copie de test.
- [ ] Mesure de chauffe et batterie ; aucun gain chiffré vérifié à ce stade.

## Limites connues

PSP expérimentale : Internet, performances, compatibilité des jeux et sauvegardes classiques non garanties ; certaines variantes du moteur ne prennent pas en charge les états. PS1/N64 et autres moteurs à confirmer sur appareil. Safari peut évincer le stockage local ; conserver des exports indépendants. Aucun audit de sécurité exhaustif, test d'intrusion ou test matériel effectué. Android et Google TV ne font pas partie de cette livraison Web.
