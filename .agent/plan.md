# Project Plan

Application Android QLibrary : Gestion de bibliothèque personnelle et suivi de lectures.
Fonctionnalités principales (MVP V1) :
- Suivi de lecture & inventaire : Statuts (À lire, En cours, Lu, En pause/Abandonné), progression (pages lues / total pages, pourcentage), dates, notes (1-5 étoiles), commentaires, filtres et tris dynamiques.
- Fiche détaillée du livre : Métadonnées (couverture, titre, sous-titre, auteur(s), éditeur, date publication, résumé, ISBN-10/13), gestion des séries (nom de la série et numéro de tome).
- Ajout par scan ISBN : Caméra avec CameraX + ML Kit (EAN-13, EAN-10), signal visuel/haptique, hydratation automatique via Google Books API et Open Library API fallback. Mode de secours/édition manuelle.
- Recherche manuelle (Titre / Auteur / Série) : APIs distantes (Google Books, Open Library) et recherche locale Room.
- Gestion des étagères personnalisées : Création/gestion d'étagères (nom, couleur/icône), relation N-N avec livres, bottom sheet d'affectation rapide.
- Interface & Design : Single-Activity avec Jetpack Compose, Material You / Material 3 (Dynamic Color, thème clair/sombre), NavigationBar (Bibliothèque, Étagères, Paramètres), ExtendedFloatingActionButton, BottomSheets (progression, étagères).
- Architecture : MVVM + Repository, Room (tables Book, Shelf, BookShelfCrossRef avec cascade), Retrofit, Coil (HTTPS urls, cache locale), CameraX + ML Kit. MinSdk 26, TargetSdk 34. Robustesse hors-ligne.

## Project Brief

# QLibrary - Project Brief (MVP)

## Features
- **Barcode (ISBN) Scan & Quick Add**: Instant book entry using CameraX and ML Kit barcode scanning with automatic metadata fetching from Google Books and Open Library APIs, as well as a manual fallback editor.
- **Library Inventory & Reading Tracker**: Monitor reading status (*To Read*, *In Progress*, *Read*, *Paused/Abandoned*) alongside page progress tracking, completion dates, 1–5 star ratings, and dynamic filtering and sorting.
- **Detailed Book View & Custom Shelves**: View full metadata (cover, title, author, publisher, ISBN, series & volume info) and organize books into customizable shelves via interactive bottom sheets.
- **Unified Local & Remote Search**: Search books across local offline storage and online APIs (Google Books, Open Library) by title, author, or series name.

## High-Level Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3 (Material You dynamic coloring, light/dark themes)
- **Navigation & Adaptive Strategy**: Jetpack Navigation 3 & Compose Material Adaptive
- **Architecture**: MVVM + Repository pattern with Kotlin Coroutines & Flow
- **Persistence**: Room Database (`Book`, `Shelf`, `BookShelfCrossRef`) for offline capability
- **Networking & Media**: Retrofit (API client) & Coil (Image loading and caching)
- **Camera & Scanning**: CameraX & ML Kit Barcode Scanning

## Implementation Steps
**Total Duration:** 21m 44s

### Task_1_DataAndNetwork: Implement Room database entities (Book, Shelf, BookShelfCrossRef), DAOs, Retrofit API endpoints for Google Books and Open Library APIs, and Repository layer with offline caching.
- **Status:** COMPLETED
- **Updates:** Room database, Retrofit network services, and Repository implementation complete and verified with unit tests.
- **Acceptance Criteria:**
  - Room DB schema created with entities for Book, Shelf, BookShelfCrossRef
  - Retrofit network clients configured for Google Books and Open Library APIs
  - Repository provides unified local and remote search and CRUD operations
  - Build passes
- **Duration:** 16m 4s

### Task_2_BarcodeScanner: Implement CameraX and ML Kit ISBN barcode scanner with automatic book metadata fetching and manual ISBN entry fallback.
- **Status:** COMPLETED
- **Updates:** CameraX & ML Kit barcode scanner implemented with permission handling, haptic feedback, duplicate detection dialog, manual ISBN fallback dialog, and ScannerViewModel tests.
- **Acceptance Criteria:**
  - CameraX preview and ML Kit Barcode Scanning integrated for ISBN detection
  - Auto-fetches book details from Google Books/Open Library on ISBN scan
  - Manual ISBN entry fallback editor provided
  - Build passes
- **Duration:** 5m 40s

### Task_3_ComposeUIAndNavigation: Build Material 3 Jetpack Compose UI screens (Library Inventory with filtering/sorting, Detailed Book View with reading tracker, Search screen, Custom Shelves bottom sheet) and Navigation setup.
- **Status:** COMPLETED
- **Updates:** Implemented LibraryScreen, BookDetailScreen, BookEditScreen, SearchScreen, ShelvesScreen, SettingsScreen, reusable Material 3 components & BottomSheets, DataStore preferences, AppContainer, and Jetpack Navigation 3 routing in MainActivity.
- **Acceptance Criteria:**
  - Library screen displays book list with status filter and sorting
  - Book detail screen shows full metadata, rating, reading progress, and shelf assignment
  - Unified local and remote search screen implemented
  - Custom shelves bottom sheet for book organization
  - Jetpack Navigation 3 flows configured
  - Build passes

### Task_4_RunAndVerify: Run and verify application stability, instruct critic_agent to verify no crashes occur, confirm alignment with user requirements, and report critical UI issues.
- **Status:** COMPLETED
- **Updates:** `testDebugUnitTest` and `assembleDebug` both succeeded with zero errors.
- **Acceptance Criteria:**
  - Make sure all existing tests pass
  - Build pass
  - App does not crash
  - Application stability verified and aligned with user MVP requirements

