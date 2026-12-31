---
name: traduire
description: Ajouter ou modifier un texte affiché, ou ajouter une langue, dans l'appli Gratitude.
---

# Traduire

L'anglais (`app/src/main/res/values/strings.xml`) est la référence. Les autres langues sont dans `values-fr`, `-it`,
`-de`, `-es`, `-pt` (brésilien), `-zh` (chinois simplifié), `-ja` et `-ko`.

## Ajouter ou modifier un texte
1. Écrire l'anglais, avec un commentaire si le contexte n'est pas évident, puis **les huit traductions**.
2. Garder les parties variables (`%1$s`, `%d`…) à l'identique ; leur ordre peut changer.
3. Pluriels : `one`, `many` et `other` en français, italien, espagnol et portugais ; `one` et `other` en anglais et
   allemand ; `other` seul en chinois, japonais et coréen.
4. Lancer `./gradlew :app:testDebugUnitTest --tests '*TranslationsTest*'`, puis le skill `captures` : regarder
   `app/src/test/screenshots/languages` pour repérer les textes coupés.

## Ton
- Chaleureux et sobre, phrases courtes, aucun jargon.
- Français : « vous ». Italien, allemand, espagnol : tutoiement. Portugais : « você ». Chinois : « 你 ».
  Japonais et coréen : forme polie.
- Éviter ce qui suppose le genre de l'utilisateur (« Pour quoi dites-vous merci » plutôt que « reconnaissant »).
- Apostrophe typographique ’ ; en français, espace insécable avant `? ! : ;`.

## Ajouter une langue
Créer `values-xx/strings.xml`, puis l'ajouter à `AppLanguage`, `language_xx` dans `values/strings.xml`,
`xml/locales_config.xml`, `localeFilters` dans `app/build.gradle.kts`, et les mots courants de `FrequentWords`.

Les traductions n'ont pas été relues par des personnes dont c'est la langue maternelle : le signaler, et accepter volontiers
leurs corrections.
