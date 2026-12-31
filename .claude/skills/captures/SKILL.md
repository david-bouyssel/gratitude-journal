---
name: captures
description: Créer, vérifier ou mettre à jour les captures d'écran de référence (tests visuels) de l'appli Gratitude.
---

# Captures de référence

Les images de `app/src/test/screenshots` sont comparées à chaque exécution de `scripts/check.sh`.

- **Ajouter une capture** : dans un test, `compose.checkScreenshot("nom_ecran") { MonEcran(...) }`, en clair et en
  sombre (`dark = true`). Utiliser des données fixes et la date `TestToday`, jamais la date du jour.
- **Enregistrer** : `./gradlew :app:recordRoborazziDebug`, puis **regarder chaque image modifiée** avant de committer.
- **Échec de comparaison** : ouvrir les fichiers `*_compare.png` dans `app/build/outputs/roborazzi`.
  Si le changement est voulu, réenregistrer. Sinon, corriger le code. Ne jamais relever le seuil de tolérance pour passer.
- Un seul écran : `./gradlew :app:recordRoborazziDebug --tests '*NomDuTest*'`.
- `languages/` : écrans principaux dans chaque langue. `large_text/` : très petit écran, texte deux fois plus grand.
- Changer d'onglet avec `performSemanticsAction(SemanticsActions.OnClick)` avant une capture : le halo d'un appui la rendrait instable.
