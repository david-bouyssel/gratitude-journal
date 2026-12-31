---
name: publier
description: Préparer une nouvelle version signée de l'appli Gratitude (numéro de version, vérifications, publication).
---

# Publier une version

**La clé de signature appartient au propriétaire.** Ne jamais la demander, la lire, l'afficher ni la copier. Elle n'existe
que dans les secrets GitHub `SIGNING_KEY_BASE64` et `SIGNING_PASSWORD`. Ne pas lancer la publication à sa place.

1. Augmenter `versionCode` (toujours +1) et `versionName` dans `app/build.gradle.kts`.
2. Si la base a changé : augmenter la version de Room et écrire la migration avec son test. Jamais de migration destructrice.
3. Vérifier que les anciens exports restent lisibles (`BackupReaderTest`).
4. `scripts/check.sh` doit afficher `CHECK OK`, et la CI être verte sur les deux émulateurs : `device_checks.py` y installe
   aussi la version optimisée, seule façon de voir un défaut causé par R8.
5. Le propriétaire fusionne dans `main`, puis lance *Actions › Publish a version*.

Essai local de `scripts/release.sh` : créer une clé jetable avec `keytool`, **hors du dépôt**, et la supprimer ensuite.
