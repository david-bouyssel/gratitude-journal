---
name: verifier
description: Compiler et tester l'appli Gratitude avant un commit, ou diagnostiquer un échec de compilation, de lint ou de test.
---

# Vérifier avant un commit

1. SDK absent (`local.properties` manquant) : lancer `scripts/setup-sdk.sh`.
2. Lancer `scripts/check.sh`. Ne committer que si la dernière ligne est `CHECK OK`.
   Enchaîner avec `&&`, jamais avec `;` ni un tuyau qui masque le code de retour.
3. En cas d'échec :
   - tests : `app/build/reports/tests/testDebugUnitTest/index.html` et `app/build/test-results/`
   - lint : `app/build/reports/lint-results-debug.txt`
   - ressource introuvable après un renommage : relancer avec `scripts/check.sh clean`, l'état incrémental est périmé.

## Ce qui ne se teste pas dans une session cloud
Il n'y a pas de virtualisation (`/dev/kvm`), donc pas d'émulateur. Les tests de `app/src/androidTest`
(chiffrement réel, Keystore) tournent sur GitHub Actions. Les compiler ici suffit avant de pousser :
`./gradlew :app:assembleDebugAndroidTest`.
