# Aether — Lecteur Musical Android Natif (Kotlin & Jetpack Compose)

Application Android native de lecture musicale locale, offline-first, conçue en Kotlin avec Jetpack Compose, Material 3 (style Liquid Glass sombre), Media3/ExoPlayer, Room, DataStore, Jetpack Glance, Coil, Retrofit/Kotlin Serialization et WorkManager.

---

## 1. Architecture du projet (MVVM & Offline-First)

- **UI (`com.example.ui.*`)** : Écrans Jetpack Compose (`HomeScreen`, `LibraryScreen`, `PlayerScreen`, `LyricsScreen`, `ShareScreen`, `StatsScreen`, `SettingsScreen`) et composants réutilisables (`LiquidGlassSurface`, `AetherArtworkImage`, `AmbientBackdrop`).
- **ViewModel (`com.example.ui.viewmodel.AetherViewModel`)** : Expose des `StateFlow` réactifs vers l'interface via `collectAsStateWithLifecycle`.
- **Moteur Audio (`com.example.player.*`)** :
  - `PlaybackService : MediaSessionService` hébergeant `ExoPlayer`, gestion du focus audio, déconnexion casque (`setHandleAudioBecomingNoisy`), réveil processeur local, égaliseur matériel (`android.media.audiofx.Equalizer`), reprise de session (`onPlaybackResumption`), comptabilisation d'écoute (règle des 30 secondes) et synchronisation des widgets Glance.
  - `PlaybackController` connecté via `MediaController`.
- **Données locales (`com.example.data.local.db`, `com.example.data.preferences`)** :
  - Base Room `AetherDatabase` (`tracks`, `playlists`, `playlist_tracks`, `listen_history`, `lyrics_cache`, `artwork_cache`).
  - `UserPreferencesRepository` (DataStore Preferences).
- **Scanner Audio (`com.example.data.scanner`)** :
  - `MediaStoreScanner` + `AudioClassifier` (filtrage des sonneries, alarmes, notifications, messages vocaux WhatsApp/Telegram, enregistrements et dossiers `.nomedia`, préservation des favoris/playlists/historique lors de la disparition temporaire d'un fichier).
  - `LrcParser` pour les fichiers `.lrc` locaux et distants.
- **Enrichissement Réseau Optionnel (`com.example.data.remote`, `data.lyrics`, `data.artwork`)** :
  - Paroles multi-fournisseurs via l'interface extensible `LyricsProviderAdapter` : `LocalLrcProvider` (fichiers `.lrc` locaux) -> `LrcLibProvider` (source principale synchronisée, sans clé API) + `GeniusMetadataProvider` (`SongMetadataProvider` pour recherche et métadonnées). Tout fournisseur futur sous licence (ex. Musixmatch) peut être branché simplement dans `AppContainer` via `LyricsProviderAdapter` sans modifier le repository ni l'interface.
  - Pochettes : Pochette intégrée -> `MusicBrainzApi` -> `CoverArtArchiveApi` (mise en cache locale multi-résolution) -> `img_default_cover`.
  - Extraction locale des couleurs via `androidx.palette.graphics.Palette` (`ColorExtractor`).
- **Partage Visuel (`com.example.share.ShareCardGenerator`)** : Génération de cartes 1:1 et 9:16 sans contrôles de lecture, sauvegarde galerie via `MediaStore` (sans permission de stockage large) et partage via `FileProvider`.
- **Widgets (`com.example.widget.PlayerWidgets`)** : Deux widgets Jetpack Glance transparents minimalistes (`CompactPlayerWidget` sans pochette, `ExpandedPlayerWidget` avec pochette).
- **Tâches différées (`com.example.worker.LibraryEnrichmentWorker`)** : WorkManager avec contraintes réseau et batterie.

---

## 2. Structure des dossiers

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/example/
│   ├── AetherApplication.kt
│   ├── MainActivity.kt
│   ├── core/model/MusicModels.kt
│   ├── data/
│   │   ├── artwork/{ArtworkRepository.kt, ColorExtractor.kt}
│   │   ├── local/db/{AetherDatabase.kt, Daos.kt, Entities.kt}
│   │   ├── lyrics/{LyricsProviders.kt, LyricsRepository.kt}
│   │   ├── preferences/UserPreferencesRepository.kt
│   │   ├── remote/LyricsAndMetadataApis.kt
│   │   ├── repository/MusicLibraryRepository.kt
│   │   └── scanner/{AudioClassifier.kt, LrcParser.kt, MediaStoreScanner.kt}
│   ├── di/AppContainer.kt
│   ├── player/{PlaybackController.kt, PlaybackService.kt}
│   ├── share/ShareCardGenerator.kt
│   ├── ui/
│   │   ├── components/GlassComponents.kt
│   │   ├── screens/{HomeScreen.kt, LibraryScreen.kt, LyricsScreen.kt, PlayerScreen.kt, SettingsScreen.kt, ShareScreen.kt, StatsScreen.kt}
│   │   ├── theme/{Color.kt, Theme.kt, Type.kt}
│   │   └── viewmodel/AetherViewModel.kt
│   ├── widget/PlayerWidgets.kt
│   └── worker/LibraryEnrichmentWorker.kt
└── res/
    ├── drawable/{ic_aether_foreground.jpg, img_default_cover.jpg, widget_glass_bg.xml, ic_widget_*.xml}
    ├── font/{plus_jakarta_sans.ttf, inter.ttf}
    ├── values/{strings.xml, themes.xml}
    └── xml/{compact_widget_info.xml, expanded_widget_info.xml, file_paths.xml}
```

---

## 3. Dépendances principales

- Kotlin `2.4.21`, Jetpack Compose BOM `2024.09.00`, Material 3, Navigation Compose `2.8.9`
- AndroidX Media3 (`media3-exoplayer`, `media3-session`, `media3-common`, `media3-ui`) `1.5.1`
- Room `2.7.0` (KSP) & DataStore Preferences `1.1.7`
- Jetpack Glance (`glance-appwidget`, `glance-material3`) `1.1.1`
- WorkManager `2.10.0`
- Coil Compose `2.7.0` & Palette KTX `1.0.0`
- Retrofit `2.12.0`, OkHttp `4.12.0`, Kotlin Serialization JSON `1.8.0`

---

## 4. Permissions Android

- `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`, Android 12 et inférieur)
- `POST_NOTIFICATIONS` (Android 13+, contrôles de lecture)
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`

---

## 5. APIs & Configuration des clés

- **LRCLIB** (`https://lrclib.net/api/`) : Source principale de paroles synchronisées et statiques, active sans clé API.
- **MusicBrainz & Cover Art Archive** (`https://musicbrainz.org/ws/2/`, `https://coverartarchive.org/`) : Actifs sans clé API (rate limit respecté à 1 req/s).
- **Genius** (`GENIUS_ACCESS_TOKEN`) : Optionnel, utilisé uniquement pour la recherche et les métadonnées musicales. Déclarez la clé dans le panneau **Secrets** d'AI Studio (sans clé, il reste proprement désactivé).
- **Extension future (ex. Musixmatch)** : Implémentez `LyricsProviderAdapter` (avec une priorité > 20) et ajoutez l'adaptateur à la liste `providers` dans `AppContainer.kt`.

---

## 6. Compilation, tests et GitHub Actions

- Compiler l'APK debug localement : `gradle :app:assembleDebug` (emplacement : `app/build/outputs/apk/debug/app-debug.apk`).
- Exécuter les tests unitaires JVM : `gradle :app:testDebugUnitTest --tests com.example.ExampleUnitTest`.
- **Télécharger l'APK depuis GitHub Actions** :
  1. Poussez votre code sur la branche principale (`main` ou `master`), ou ouvrez l'onglet **Actions** de votre dépôt GitHub puis sélectionnez **Build Android Debug APK** -> **Run workflow** pour lancer un build manuel.
  2. Cliquez sur l'exécution terminée, puis descendez jusqu'à la section **Artifacts**.
  3. Téléchargez **`aether-debug-apk`**, décompressez l'archive ZIP et installez **`app-debug.apk`** sur votre appareil Android.

