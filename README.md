# OldGamePlayers — 1.0 RC1

Old games. New experience. Lecteur rétro Web/PWA indépendant, sans ROM distribuée.

## État de la version

Candidat à la version 1.0, pas encore déclaré stable. Les moteurs sont inchangés.

## Audit de code

- Syntaxe JavaScript des trois pages principales et du service worker vérifiée.
- Stockage IndexedDB existant, sans changement de schéma ni d'identifiants ROM.
- Sauvegardes : remplacement et copie précédente atomiques, refus d'écriture sur version concurrente, récupération depuis Fichiers et récupération dans le lecteur.
- Cloud : intégrité SHA-256, confirmation avant remplacement, copie locale et transaction atomique déjà présentes. Connexion réelle non testée.
- Cache moteur distinct des jeux et sauvegardes. Test réel hors connexion restant.
- Noms et étiquettes : calcul local, images personnelles conservées.

## Validation sur appareil avant 1.0 stable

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
