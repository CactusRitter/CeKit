# Ce Kit: qué hay en los módulos comunes

Inventario (2026-11-27). Mirarlo antes de programar algo que quizá ya exista; actualizarlo en el mismo commit que cambie el kit. Cada app lo usa como submódulo `CeKit` (Celander en `android/CeKit`). El repo es público: nada privado aquí.

| Parte | Qué ofrece | Cemail | Cenotes | Celander |
|---|---|---|---|---|
| kit `ui/glass` | superficies de cristal, GlassSwitch/Slider/Progress, TaskCheckbox, `GlassPill` (con `PillIcon`, o `PillTab` con nombre para barras inferiores), `ActionPill`/`PillAction` (barra inferior con las acciones de lo que está abierto) y `endingAbovePill`/`pageEnd`/`trimBottom` (cómo acaba una tarjeta encima de ella), sombras, movimiento | sí | sí | sí |
| kit `ui` | GlassDialog (también sin botón de confirmar, con filas `GlassDialogRow` para elegir)/Sheet/Menu/Drawer/TextField, SoftButton, AccentButton, chips, WheelPicker, Haptics, iconos, CeSizes | sí | sí | sí |
| kit `ui/CeMotion.kt` | nada aparece ni se va de golpe: `CeOverlay` (pantalla entera sobre otra), `CePages` (páginas de un sitio), `CeSwap` (una cosa por otra), `CeReveal` (bloque que se abre en su sitio), `CeLeaving` (envuelve un GlassDialog/GlassSheet que sale de un `if` o `?.let`, para que se vea cerrarse), `CeItem` (fila de lista o cuadrícula; necesita `key`), `animatedFill` (fondo que a veces no está) | sí | sí | sí |
| kit `ui/theme` | CeTheme, Skin, Appearance, acentos | sí | sí | sí |
| kit `ui/settings` | AppearancePage, SettingsCard, SwitchRow, ChoiceChip, IconBubble, BigRow | sí | sí | sí |
| kit `ui/update`, `update` | UpdateBanner, UpdatesPage, DiagnosticsPage, WhatsNew, notas de versión; `ApkIdentity`: solo se abre el instalador con esta misma app, más nueva y con su firma | sí | sí | sí |
| kit `log` | AppLog, CrashLog, `Health` (informe de salud: una línea al día con tamaños, memoria, arranque y las cantidades que dé la app en `Health.counts`; permisos y cierres hechos por Android; sale solo al final del registro compartido, para la líder) | sí | sí | sí |
| kit `backup` | BackupFormat, PrefsBackup (`importChecked`: si la app no puede leer lo restaurado, todo vuelve a como estaba); `BackupController.beforeCreate` para pedir algo antes de crear la copia | ambos | ambos | solo BackupFormat |
| kit `net/CeHttp` | cliente HTTP | sí | no | sí |
| kit `places` | recordatorios en un lugar: `Geofences` (geovallas de Play Services: `watch`, `crossing` —una salida solo cuenta si una lectura nueva la confirma; si no, vuelve a mirar a los 5 min—, `allowed`), `PlaceDialog` (al llegar/salir, buscar, «estoy aquí», permiso), `PlaceChip`. La app añade `kitLibs.play.services.location`, los permisos y su receptor | no | sí | sí |
| kit `notify` | canales de notificación | sí | no | sí |
| kit `settings/CommonSettings`, `CeKit` | ajustes comunes e inicio en Application | ambos | ambos | solo CeKit |
| kit `ui/Dockable`, `ui/Centered` | columna de pantalla ancha (Ajustes a izq./centro/dcha.) | ambos | ambos | sí |
| kit `ui/settings/orderedSettingsRows` | orden común de la lista principal de Ajustes: Apariencia, filas propias, Actualizaciones, Copia de seguridad, Diagnóstico | Cemail, Cenotes, Cehome, Celander | | sí |
| kit `ui/glass/SlidingPill` | píldora deslizante: segmentos medidos, resorte, ancla durante el arrastre, hápticos, separador y `trailing` fuera del arrastre | Cenotes (vista), Celander (navegación) | | sí |
| kit `ui/CeBars` (`CeBackHeader`, `CeSearchHeader`, `CeSelectionHeader`, `fadingSides`) | cabecera de volver, de búsqueda, de selección (X, número y acciones) y borde difuminado de filas deslizables | Cemail, Cenotes, Celander, Cehome | | sí |
| kit `ui/CeRadius`, `CeFabSize` | radios de esquina por función y tamaño del botón flotante | las cuatro | | sí |
| kit `ui/settings/SettingsShell`, `rememberRawText` | armazón de Ajustes (cabecera con botón de volver y título centrado, sin barra; transición, scroll, dock, overlay; `background=false` con fondo compartido; `modalOpen`) | Cehome, Cenotes, Cemail | Celander (solo la pantalla principal) | sí |
| kit `ui/settings/SideChoiceCard` | tarjeta «lado» Izquierda/Derecha, solo en pantalla ancha | Cemail (lista) | no | Cehome (panel de aparato, pendiente) |
| kit `ui/CeHeader`, `CeHeaderTitle`, `CeHeaderHeight` | fila superior de pantalla (botón, título centrado, botón; subtítulo opcional) | Cemail | por migrar | por migrar |
| kit `ui/Feedback` | GlassSnack + GlassSnackbarHost (snackbar de vidrio con acción), EmptyState, ErrorState | Celander, Cemail (deshacer), Cenotes (deshacer) | idem | no (usa Toast en 0) |
| kit `ui/settings/SettingsRows` | SettingsRow, SettingsSwitchRow, SettingsChoiceRow, SettingsDivider, settingsGroup (filas de Ajustes sobre tarjeta de cristal) | Celander | M, N por migrar si las necesitan |
| kit `ui/SnackHost`, `LocalSnack`, `TwoPane`, `DrawerRow`, `DrawerSettingsButton` | snackbar común (sustituye Toast), dos paneles lista+detalle, filas del menú lateral | Cemail, Cenotes, Celander (Cehome: menú) | hechos |
| `auth` | GoogleAuth, MicrosoftAuth, TokenStore, TokenProvider (`idToken`: prueba de quién es la cuenta, para el relay de avisos), TokenFailure, AccountPhotos; tema `Theme.CeKit.SignInReturn` de la vuelta del login de AppAuth (sin él la app se cierra al volver) | sí | no | sí |

La tabla sale de buscar imports y nombres en el código; «no» significa que no se ha encontrado uso.
