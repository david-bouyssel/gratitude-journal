# Gratitude — journal de gratitude Android

Appli Kotlin + Jetpack Compose, un seul module `app`, Android 10 (API 29) et plus.
Le propriétaire du projet parle français : lui répondre en français, sans jargon.
Code, commentaires et messages de commit en anglais ; documentation en français.

## Règles à ne jamais enfreindre
- **100 % local.** Pas de permission `INTERNET` ni `ACCESS_NETWORK_STATE`, pas d'analytics, pas de rapport
  de plantage distant. Avant d'ajouter une bibliothèque, vérifier les permissions qu'elle fusionne dans le manifeste.
- **Pas de copie hors de l'appli à l'insu de l'utilisateur.** Sauvegarde cloud et transfert d'appareil restent désactivés.
- **Aucune donnée du journal dans les logs, les notifications ou les messages d'erreur.**
- **La base est chiffrée** ; sa clé est protégée par l'Android Keystore. Ne jamais écrire la clé en clair.
- **Ne jamais committer** de clé de signature ni de mot de passe.
- `applicationId` = `io.github.davidbouyssel.gratitude`, définitif.
- Ne pas ouvrir ni réutiliser le dépôt `gratitude-android-apple`.

## Règles métier
- 0 à 3 gratitudes par jour. Jours passés modifiables, jours futurs interdits.
- Destinataire obligatoire, texte obligatoire, catégorie facultative.
- Destinataire ou catégorie déjà utilisé : on le masque, on ne le supprime pas.
- Rappel approximatif (aucune permission d'alarme exacte), une seule relance 1 h après, désactivable.
- Import : fusion ou remplacement, au choix à chaque fois. En fusion, l'existant est prioritaire.
- Export : JSON lisible, ou protégé par mot de passe si l'utilisateur le demande.
- Verrouillage par empreinte ou code : facultatif, désactivé par défaut.
- Non retenu : blocage des captures d'écran.

## Méthode
- Un commit par action, sur la branche `v1`. Avant chaque commit : `scripts/check.sh` doit afficher `CHECK OK`.
- Tout comportement nouveau arrive avec son test.
- Dire clairement ce qui n'a pas pu être testé.
- Pas de texte affiché en dur dans le code : tout passe par `strings.xml`, dans les 9 langues (skill `traduire`).

## Commandes
- Installer le SDK sur une machine neuve : `scripts/setup-sdk.sh`
- Tout vérifier : `scripts/check.sh` (skill `verifier`)
- Tests sur émulateur (GitHub Actions) : `scripts/emulator-tests.sh`, dont `scripts/device_checks.py` pour le
  redémarrage réel du téléphone et l’effacement complet
- Version signée : `scripts/release.sh`, lancé par `.github/workflows/release.yml` (skill `publier`)

## Garde-fous automatiques
- Permissions : liste blanche `allowedPermissions` dans `app/build.gradle.kts`, contrôlée sur le manifeste fusionné
  (debug et release). N'y ajouter une permission qu'avec une raison écrite et l'accord du propriétaire.
- `TranslationsTest` : aucun texte manquant ni partie variable différente dans une langue.
- `AccessibilityTest` : contraste, taille des zones à toucher et libellés lus à voix haute, sur chaque écran.
- `PrivateTypingTest` : le clavier ne doit pas apprendre ce qui est écrit dans le journal.
- `PrivacyTest` : sauvegarde et transfert d'appareil désactivés.

## Format d'export
- JSON lisible (`BackupFile`) ou enveloppe chiffrée (`EncryptedBackupFile` : PBKDF2-HMAC-SHA256, 600 000 tours,
  puis AES-256-GCM). Il contient les gratitudes et les listes, jamais les réglages.
- Les anciens fichiers doivent rester lisibles : on ajoute des champs, on n'en renomme ni n'en supprime aucun.
- Le mot de passe n'est jamais enregistré ; il ne reste en mémoire que le temps de l'export ou de l'import.
