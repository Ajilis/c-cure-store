# C-Cure Store — application Android

Store alternatif open source : il affiche le catalogue publié par le dépôt
[`c-cure-catalog`](https://github.com/Ajilis/c-cure-catalog) et installe chaque application
**directement depuis les releases GitHub de son projet d'origine**.

## Fonctionnalités (v0.1)

- Catalogue avec recherche, filtres (toutes / installées / mises à jour) et catégories, consultable hors ligne
- Fiche détaillée : version, date, taille, licence, étoiles, notes de version, avertissements, liens vers le code source
- Choix automatique de l'APK adapté au téléphone (arm64, armv7, x86_64… ou universel)
- Téléchargement avec progression et annulation
- Vérifications avant installation : SHA-256 du fichier, nom de paquet, certificat épinglé dans la fiche,
  même développeur que la version déjà installée
- Installation via `PackageInstaller` (mises à jour sans confirmation sur Android 12+ quand le store est l'installateur d'origine)
- Détection des mises à jour des apps installées, ouverture et désinstallation
- Thème Material 3 avec couleurs dynamiques, interface en français et en anglais

## Ouvrir et compiler

Prérequis : Android Studio récent (AGP 9.5), JDK 17.

```bash
./gradlew assembleDebug          # APK dans app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # tests de la logique (choix d'APK, versions, lecture du catalogue)
```

Pour pointer vers un autre catalogue (test local, fork) :

```bash
./gradlew assembleDebug -Pstore.catalogUrl=https://exemple.github.io/c-cure-catalog/index.json
```

La version de debug s'installe à côté de la version normale (`io.github.ajilis.ccurestore.debug`).

## Architecture

```
app/src/main/java/io/github/ajilis/ccurestore/
├── StoreApplication.kt        conteneur de dépendances, client HTTP, chargeur d'images Coil
├── MainActivity.kt            point d'entrée, lance les confirmations d'installation au premier plan
├── data/
│   ├── CatalogModels.kt       modèles de index.json (contrat avec c-cure-catalog)
│   ├── CatalogRepository.kt   téléchargement + cache local du catalogue
│   ├── InstalledAppsRepository.kt  apps présentes sur l'appareil, empreintes de signature
│   └── AppStatus.kt           choix de l'APK selon l'ABI, comparaison de versions (logique pure, testée)
├── install/
│   ├── ApkDownloader.kt       téléchargement + vérification SHA-256
│   ├── ApkInstaller.kt        vérifications + session PackageInstaller
│   ├── InstallResultReceiver.kt  résultat des sessions
│   └── InstallEvents.kt       pont receiver → interface
└── ui/
    ├── StoreViewModel.kt      état de l'écran, orchestration téléchargement/installation
    ├── StoreApp.kt            navigation liste ↔ fiche, dialogues, snackbars
    ├── screens/               CatalogScreen, AppDetailScreen
    ├── components/            icône, statut, libellés d'avertissement
    └── theme/
```

Pas de framework d'injection, pas de bibliothèque de navigation : deux écrans, un ViewModel.
Dépendances : Compose Material 3, OkHttp, kotlinx.serialization, Coil.

## Publier une version du store

1. Créer une fois la clé de signature (à conserver précieusement, hors du dépôt) :
   ```bash
   keytool -genkeypair -v -keystore release.jks -alias store -keyalg RSA -keysize 4096 -validity 10000
   base64 -w0 release.jks   # valeur du secret STORE_KEYSTORE_BASE64
   ```
2. Dans **Settings → Secrets and variables → Actions**, ajouter `STORE_KEYSTORE_BASE64`,
   `STORE_KEYSTORE_PASSWORD`, `STORE_KEY_ALIAS` (`store`) et `STORE_KEY_PASSWORD`.
3. `git tag v0.1.0 && git push --tags` : le workflow publie `CCureStore-0.1.0.apk` dans les releases.
4. Pour que le store se mette à jour lui-même, ajouter sa fiche au catalogue
   (`apps/io.github.ajilis.ccurestore.json`, `repo: Ajilis/c-cure-store`), avec l'empreinte affichée
   par le workflow dans `signingCertSha256`.

## Vérification des développeurs Android (important)

Google déploie la vérification obligatoire des développeurs : déjà active depuis le 30 septembre 2026
au Brésil, en Indonésie, à Singapour et en Thaïlande, elle s'étend à tous les pays et à toutes les
sources d'installation à partir de janvier 2027. Sur les appareils certifiés, une app dont le
développeur n'est pas enregistré auprès de Google ne s'installe plus normalement : l'utilisateur doit
passer par le « parcours avancé » (réglage unique avec 24 h d'attente) ou par ADB.

Conséquences pour ce projet :

- **Le store lui-même** : enregistrer `io.github.ajilis.ccurestore` et sa clé dans l'Android Developer Console
  (compte complet à 25 $ avec pièce d'identité, ou compte gratuit « distribution limitée » plafonné à 50 appareils).
- **Les apps du catalogue** : si leur développeur ne s'est pas enregistré, l'installation peut être
  refusée par le système ; l'app affiche alors « Installation bloquée par le système ». Il est utile
  d'expliquer le parcours avancé aux utilisateurs dans la documentation du store.

## Renommer

- Nom affiché : `app_name` dans `app/src/main/res/values/strings.xml`
- Identifiant : `namespace` et `applicationId` dans `app/build.gradle.kts`, puis déplacer le
  dossier `java/io/github/ajilis/ccurestore` (Android Studio : *Refactor → Rename package*)
- À faire **avant** la première version publiée : l'identifiant ne peut plus changer ensuite.

## Pistes pour la suite

- Vérification périodique des mises à jour en arrière-plan (WorkManager + notification)
- Plusieurs catalogues (comme les dépôts F-Droid) et réglages
- Captures d'écran dans les fiches (`fastlane/metadata/android/*/images/phoneScreenshots`)
- Prise en charge de GitLab / Codeberg côté catalogue
