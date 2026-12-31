# Gratitude

Un journal de gratitude pour Android : chaque jour, jusqu'à trois gratitudes. À qui ? Pour quoi ?

<p>
  <img src="app/src/test/screenshots/languages/fr_day.png" width="200" alt="Écriture du jour">
  <img src="app/src/test/screenshots/languages/fr_calendar.png" width="200" alt="Calendrier">
  <img src="app/src/test/screenshots/languages/fr_stats.png" width="200" alt="Statistiques">
  <img src="app/src/test/screenshots/languages/fr_settings.png" width="200" alt="Réglages">
</p>

## Ce que fait l'appli
- **Écrire** : 0 à 3 gratitudes par jour, avec un destinataire, un texte et une catégorie facultative. Les jours passés
  restent modifiables.
- **Rappel** quotidien à l'heure choisie, seulement si rien n'est écrit, avec une seule relance une heure après.
- **Calendrier** pour relire, **statistiques** pour voir sa régularité, qui l'on remercie et pour quoi.
- **Listes** de destinataires et de catégories à compléter ou à masquer.
- **Export et import** dans un fichier, protégé par un mot de passe si on le souhaite.
- **Verrouillage** facultatif par empreinte, visage ou code du téléphone.
- **Neuf langues** : français, anglais, italien, allemand, espagnol, portugais (Brésil), chinois simplifié, japonais, coréen.

Il faut Android 10 ou plus récent.

## Vie privée
- L'appli **n'a pas la permission d'accéder à Internet** : elle ne peut rien envoyer.
- Le journal est chiffré sur le téléphone ; sa clé est gardée par Android.
- Ni sauvegarde Google ni transfert automatique vers un autre téléphone. **Si vous perdez le téléphone ou désinstallez
  l'appli, le journal est perdu, sauf si vous l'avez exporté.** Pensez à exporter de temps en temps.
- Un export sans mot de passe est lisible par quiconque obtient le fichier. Un mot de passe oublié est irrécupérable.
- Avec le verrouillage, l'aperçu dans la liste des applis récentes est masqué à partir d'Android 13. Sur Android 10 à 12,
  il reste visible.
- L'appli demande au clavier de ne rien retenir de ce qui est écrit. Les claviers courants respectent cette demande, mais
  Android ne peut pas les y obliger.

## Installer
1. Sur le téléphone, ouvrir la page [Releases](https://github.com/david-bouyssel/gratitude-journal/releases) et
   télécharger le fichier `.apk` de la dernière version.
2. L'ouvrir, et accepter l'installation depuis cette source quand Android le demande.

Pour mettre à jour, installer la nouvelle version par-dessus, sans désinstaller l'ancienne : le journal est conservé.

## Publier une version

### Une seule fois : créer la clé de signature
La clé prouve qu'une mise à jour vient bien de vous. **Ne la donnez à personne, pas même à une IA. Si vous la perdez,
vous ne pourrez plus mettre à jour l'appli déjà installée.**

1. Installer [Java 21](https://adoptium.net), puis ouvrir un terminal et taper :
   ```bash
   keytool -genkeypair -keystore gratitude.p12 -storetype PKCS12 -alias gratitude -keyalg RSA -keysize 4096 -validity 10000
   ```
   Choisir un mot de passe long. Les autres questions sont facultatives, et les réponses sont **visibles dans l'appli
   publiée** : un prénom ou « Gratitude » suffit.
2. Garder `gratitude.p12` et son mot de passe en deux endroits sûrs, hors de ce dépôt.
3. Transformer la clé en texte. Sur Mac ou Linux :
   ```bash
   openssl base64 -A -in gratitude.p12 -out cle.txt
   ```
   Sur Windows (PowerShell) :
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\gratitude.p12")) | Set-Content cle.txt
   ```
4. Sur GitHub : *Settings › Secrets and variables › Actions › New repository secret*. Créer `SIGNING_KEY_BASE64` avec le
   contenu de `cle.txt`, puis `SIGNING_PASSWORD` avec le mot de passe. Supprimer ensuite `cle.txt`.

### À chaque version
1. Dans `app/build.gradle.kts`, augmenter `versionCode` de 1 et changer `versionName` (inutile pour la toute première).
2. Fusionner dans `main`.
3. Sur GitHub : *Actions › Publish a version › Run workflow*. Tout est vérifié, signé, puis publié dans Releases.

Le même lancement prépare aussi le format du Play Store (`.aab`), à récupérer en bas de la page du lancement.

## Développer
```bash
scripts/setup-sdk.sh   # Installe les outils Android sur une machine neuve
```
```bash
scripts/check.sh       # Compile et lance toutes les vérifications
```

Les tests qui ont besoin d'un téléphone tournent sur GitHub, sur des émulateurs Android 10 et 16. Les règles du projet
sont dans [CLAUDE.md](CLAUDE.md), et les guides pour les IA dans `.claude/skills`.
