# QLibrary

**QLibrary** est une application Android de gestion de bibliothèque personnelle développée en **Kotlin** avec **Jetpack Compose** et **Material 3**.

Organisez vos livres par étagères et collections, scannez vos codes-barres ISBN pour ajouter rapidement vos ouvrages, personnalisez la tranche de chaque livre et retrouvez votre bibliothèque directement sur votre écran d'accueil grâce au widget Étagère.

---

## Note sur la conception

Ce projet a été **entièrement vibecodé** (développé avec l'assistance de l'IA).

Cette approche ne représente pas nécessairement la meilleure façon de concevoir et structurer un projet logiciel, mais elle a été choisie volontairement **à des fins d'apprentissage** et d'expérimentation. Certains choix techniques ou d'architecture peuvent donc être perfectibles.

---

## Fonctionnalités principales

### Gestion de la bibliothèque
- **Vues liste et grille** avec tri multi-critères (date d'ajout, titre, auteur, série, progression) et filtrage (étagère, collection, statut de lecture).
- **Actions par lot** via la sélection multiple (statut, étagères, collection, suppression).
- **Fiche détaillée** : métadonnées bibliographiques, statut et progression par pages, note par étoiles, notes personnelles, couverture personnalisable (appareil photo / galerie) et personnalisation de la tranche.
- **Édition complète** : ajout, modification et suppression manuelle de livres.

### Étagères et collections
- Création, édition et suppression d'**étagères** personnalisées, avec accès rapide à la *Pile à lire*.
- Regroupement des ouvrages en **collections** avec association automatique collection ↔ étagères.

### Ajout rapide par scan et recherche en ligne
- **Scanner ISBN** (CameraX + ML Kit Barcode Scanning) avec saisie manuelle et détection des doublons.
- **Recherche locale et en ligne** avec récupération automatique des métadonnées depuis :
  - **Google Books API**
  - **Open Library API**
  - **Catalogue BnF** (en secours lors du scan ISBN)

### Personnalisation visuelle & Widget d'écran d'accueil
- **Tranches de livres personnalisables** : extraction automatique des couleurs depuis la couverture, palette de 24 teintes de reliure, inversion rapide des couleurs et **10 styles de tranches** (Classique, Pléiade, Épuré, Encadré, Bicolore, Étiquette, Demi-reliure, Art Déco, Ornements, Ruban).
- **Widget Étagère responsive** (1 à 4 étages selon la hauteur) :
  - Tranches proportionnelles au nombre de pages, livres penchés et piles horizontales déterministes.
  - Marque-page visuel sur les lectures en cours et hauteur harmonisée par collection ou série.
  - Finition **Dynamique** (Material You) et **4 finitions de bois** (Chêne, Noyer, Bouleau, Ardoise), fond Bibliothèque ou Transparent.
  - Aperçu en direct, en-tête masquable et **Mode avancé** (réorganisation manuelle, tri rapide, serre-livres décoratifs).

### Données, synchronisation & paramètres
- **Statistiques de lecture**, thème (Système / Clair / Sombre) et couleurs dynamiques.
- **Import / Export CSV** compatible Excel (BOM UTF-8, séparateur virgule ou point-virgule) avec détection des doublons.
- **Synchronisation Wi-Fi locale** entre deux appareils QLibrary via découverte NSD / mDNS et échange TCP bidirectionnel.
- **Vérification des mises à jour** via les releases GitHub (`NotXaze/QLibrary`).

---

## Stack technique

- **Langage** : Kotlin
- **UI** : Jetpack Compose, Material 3, Navigation 3, Coil
- **Persistance** : Room (`AppDatabase` v6 avec migrations 1 → 6) & DataStore Preferences
- **Scan** : CameraX & ML Kit Barcode Scanning
- **Réseau** : Retrofit, OkHttp, Moshi & parsing XML (BnF)
- **Injection de dépendances** : conteneur manuel (`QLibraryApplication`, `AppContainer`)
- **Tests** : JUnit, Kotlinx Coroutines Test, Espresso

---

## Configuration Android

| Paramètre | Valeur |
| :--- | :--- |
| `minSdk` | 28 (Android 9.0) |
| `targetSdk` / `compileSdk` | 37 |
| `versionName` | `1.3.2` (`versionCode = 8`) |
| `applicationId` | `com.example.qlibrary` |

---

## Installation sur Android

1. Téléchargez la dernière version de l'APK depuis les [Releases GitHub](https://github.com/NotXaze/QLibrary/releases).
2. Ouvrez le fichier `.apk` téléchargé depuis vos notifications ou votre gestionnaire de fichiers.
3. Si Android bloque l'installation, autorisez votre navigateur ou gestionnaire de fichiers à **installer des applications inconnues** (*Paramètres → Applications → Accès spécial → Installation d'applis inconnues*), puis confirmez l'installation.
4. Lancez **QLibrary**.

### Mises à jour

- L'application intègre une vérification des mises à jour basée sur les Releases GitHub (`NotXaze/QLibrary`).
- Lorsqu'une nouvelle version est disponible, téléchargez et installez le nouvel APK **par-dessus l'ancienne version** (sans la désinstaller) : vos livres, étagères, collections et paramètres sont conservés.

---

## Compilation & tests

Ouvrez le projet dans **Android Studio** ou utilisez Gradle en ligne de commande depuis la racine du dépôt :

```bash
# Compiler l'APK debug
./gradlew assembleDebug

# Lancer les tests unitaires
./gradlew testDebugUnitTest
```

### Signature release (optionnel)
La signature `release` lit automatiquement les variables d'environnement ou un fichier `keystore.properties` à la racine du dépôt :
- `KEYSTORE_FILE` / `storeFile`
- `KEYSTORE_PASSWORD` / `storePassword`
- `KEY_ALIAS` / `keyAlias`
- `KEY_PASSWORD` / `keyPassword`

---

## Structure du projet

```text
app/src/main/java/com/example/qlibrary/
├── data/
│   ├── local/          # Room (AppDatabase, DAOs, entités, relations)
│   ├── preferences/    # DataStore Preferences
│   ├── remote/         # Retrofit, APIs (Google Books, Open Library, BnF, GitHub), mappers
│   └── repository/     # BookRepository et modèles métier
├── di/                 # AppContainer
├── ui/                 # Écrans Compose (bibliothèque, détail, édition, scan, recherche, paramètres...)
├── util/               # CSV, Wi-Fi sync, couleurs de tranche, mises à jour
└── widget/             # Provider, configuration, layout, rendu et budget mémoire du widget Étagère
```

---

## Licence

Ce projet est distribué sous licence **GNU General Public License v3.0 (GPLv3)**. Voir le fichier [LICENSE](LICENSE) pour plus de détails.
