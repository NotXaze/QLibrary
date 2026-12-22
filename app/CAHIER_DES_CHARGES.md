# Cahier des charges — QLibrary

## 1. Présentation générale
**QLibrary** est une application Android de gestion de bibliothèque personnelle développée en Kotlin avec Jetpack Compose et Material 3 (`minSdk = 28`, `targetSdk = 37`, `compileSdk = 37`).

---

## 2. Fonctionnalités principales

### 2.1. Gestion de la bibliothèque
- Consultation de la collection de livres en vue liste ou grille (`LibraryScreen`).
- Tri multi-critères (date d'ajout, titre, auteur, série, progression) et filtrage (étagère, collection, statut de lecture).
- Sélection multiple et actions par lot (changement de statut, ajout aux étagères, attribution à une collection, suppression).
- Fiche détaillée d'un livre (`BookDetailScreen`) : informations bibliographiques, statut de lecture, progression par pages, note par étoiles, notes personnelles, étagères associées, collection, couverture personnalisable (appareil photo / galerie via `CoverImageStorage`) et personnalisation de la tranche (couleurs et style).
- Ajout, modification et suppression d'un livre (`BookEditScreen`).

### 2.2. Étagères et collections
- Création, édition, suppression et filtrage par étagères (`ShelvesScreen`, `Shelf`, relation N-N `BookShelfCrossRef` avec `position`), plus accès rapide à la « Pile à lire ».
- Regroupement de livres en collections (`BookCollection`) et association automatique collection ↔ étagères (`CollectionShelfCrossRef`).

### 2.3. Ajout rapide par scan et recherche en ligne
- **Scanner ISBN** (`CameraScanScreen`, `IsbnBarcodeAnalyzer`, `IsbnValidator`) : détection de codes-barres via CameraX et ML Kit Barcode Scanning, saisie manuelle d'ISBN et détection de doublons.
- **Recherche en ligne** (`SearchScreen`) : recherche locale instantanée et récupération automatique des métadonnées depuis plusieurs sources :
  - Google Books API (`GoogleBooksApiService`)
  - Open Library API (`OpenLibraryApiService`)
  - Catalogue BnF (`BnfApiService`, `BnfXmlParser`) en secours lors du scan ISBN

### 2.4. Personnalisation visuelle, Widgets & Données
- **Tranches de livres** (`SpineComponents`, `SpineColorExtractor`, `SpineArtworkRenderer`) : extraction automatique de couleurs depuis la couverture, palette de 24 teintes de reliure, inversion rapide des couleurs et galerie visuelle en direct de 10 styles de tranches (Classique, Pléiade, Épuré, Encadré, Bicolore, Étiquette, Demi-reliure, Art Déco, Ornements, Ruban) avec rendu unifié réaliste (mors de reliure, typographie adaptée, numéro de tome).
- **Paramètres** (`SettingsScreen`, `UserPreferencesRepository`) : statistiques de lecture, gestion du thème (Système / Clair / Sombre) et couleurs dynamiques (DataStore Preferences).
- **Import / Export CSV** (`CsvHelper`) : sauvegarde et restauration complète avec détection des doublons et compatibilité Excel (BOM UTF-8, virgule ou point-virgule).
- **Synchronisation Wi-Fi locale** (`WifiSyncManager`, `WifiSyncProtocol`) : découverte d'appareils QLibrary sur le même réseau via NSD / mDNS et échange bidirectionnel TCP.
- **Widget d'écran d'accueil** :
  - Widget Étagère (`ShelfWidgetProvider`, `ShelfWidgetConfigActivity`, `ShelfWidgetPreview`, `ShelfWidgetComposerComponents`, `ShelfWidgetPreferences`, `ShelfWidgetLayout`, `ShelfWidgetRenderer`, `ShelfWidgetUpdater`, `WidgetBitmapBudget`, `WidgetUpdateSupport`, `ShelfBookend`, `ShelfBookendRenderer`) : bibliothèque responsive sur 1 à 4 étages selon la hauteur du widget, tranches proportionnelles au nombre de pages, livres penchés et piles horizontales déterministes, hauteur harmonisée par collection ou série, marque-page visuel sur les lectures en cours, finition Dynamique (Material You) et 4 finitions de bois (Chêne, Noyer, Bouleau, Ardoise), fond Bibliothèque ou Transparent, en-tête natif masquable avec compteur de surplus et reconfiguration rapide, aperçu réel en direct, et **Mode avancé** exclusivement dans la configuration du widget (réorganisation manuelle des livres, tri rapide et insertion de serre-livres décoratifs). Budget mémoire bitmap borné (`WidgetBitmapBudget`) et mises à jour sérialisées par widget (`WidgetUpdateSupport`).

---

## 3. Architecture technique

- **UI** : Jetpack Compose, Material 3, Navigation 3 (`androidx.navigation3`), Coil pour le chargement d'images.
- **Persistance locale** : Room (`AppDatabase` v6 avec migrations 1→6 : `BookDao`, `ShelfDao`, `CollectionDao`) et DataStore Preferences.
- **Réseau** : Retrofit, OkHttp (`NetworkClient`), Moshi (`MoshiConverterFactory`) et parsing XML pour la BnF.
- **Injection de dépendances** : conteneur manuel porté par l'application (`QLibraryApplication`, `AppContainer`).
- **Tests** : tests unitaires JUnit / Coroutines Test (`BookRepositoryTest`, `BookRepositoryApiTest`, `IsbnValidatorTest`, `ScannerViewModelTest`, `SpineColorExtractorTest`, `ShelfWidgetLayoutTest`, `ShelfWidgetConfigTest`, `CsvHelperTest`, `WifiSyncProtocolTest`).
