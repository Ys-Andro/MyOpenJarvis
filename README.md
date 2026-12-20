# JarvisAI 3.0 (Android)

Asistente inteligente para Android construido con **Kotlin**, **Jetpack Compose**, **Material Design 3** y una arquitectura multimodelo con validación real HTTP, memoria local persistente, voz en directo y automatización segura del dispositivo.

---

## 1. Arquitectura del proyecto

El código fuente principal se organiza en `app/src/main/java/com/example/jarvisai/` con separación por responsabilidades:

- **`presentation/`**: Pantallas y componentes de Jetpack Compose (`chat`, `settings`, `device`, `history`, `memory`, `documents`, `agent`, `voice`, `components`) junto con sus `ViewModel` y coordinadores de estado.
- **`domain/`**: Modelos de dominio, catálogo centralizado de modelos (`ModelRegistry`), reglas de compatibilidad por modalidad y contratos de repositorio.
- **`data/`**: Clientes API por proveedor, validadores de credenciales, almacenamiento local (**Room** y **DataStore**), `SecureSecretStore`, orquestador de agente, servicios en primer plano y control de dispositivo (`DeviceController` con `DeviceAppLauncher`, `DeviceHardwareController` y `DeviceExternalIntents`).
- **`di/`**: Contenedor de dependencias (`AppContainer`).
- **`ui/`**: Sistema de diseño centralizado (`Theme.kt`, tokens de color/espaciado/tipografía) y mascota vectorial animada (`JarvisMascot` + renderizadores faciales y de superposición).

---

## 2. Configuración de proveedores de IA

Todos los proveedores se configuran en una única sección dentro de **Ajustes → Proveedores de IA**. Las credenciales se cifran localmente con `SecureSecretStore` (Android Keystore) y pueden coexistir simultáneamente:

| Proveedor | ID | Credencial requerida | Notas |
|-----------|----|----------------------|-------|
| Google Gemini | `gemini` | Clave API | Compatible con texto, visión y audio según el modelo |
| OpenAI | `openai` | Clave API | Modelos de texto y visión |
| Anthropic Claude | `anthropic` | Clave API | Modelos Claude con soporte de visión |
| NVIDIA NIM | `nvidia` | Clave API | Nemotron, Lightning y modelos compatibles |
| Groq | `groq` | Clave API | Inferencia rápida compatible con OpenAI |
| DeepSeek | `deepseek` | Clave API | Modelos de chat y razonamiento |
| OpenRouter | `openrouter` | Clave API | Enrutador multimodelo |
| Servidor personalizado | `custom_openai` | URL base (`/v1`) + clave opcional | Cualquier endpoint compatible con OpenAI API |

### Validación real de conexión
El botón **Verificar** realiza una solicitud HTTP real contra el proveedor correspondiente y clasifica el resultado en:
- **Conectado** (autenticación y acceso confirmados; descubre modelos disponibles)
- **Clave inválida**, **Permisos insuficientes**, **Cuota agotada**, **Límite de solicitudes**, **Modelo no disponible**, **Error de conexión** o **Error desconocido**

### Respaldo automático controlado
Desde **Ajustes → Proveedores de IA → Respaldo automático** puedes definir el orden de prioridad entre proveedores configurados. Jarvis nunca sustituye un modelo silenciosamente ni usa proveedores sin credenciales: cuando aplica respaldo, muestra un aviso visible en el chat indicando el modelo solicitado y el ejecutado.

### Clave opcional en compilaciones de depuración
Para pruebas locales de Gemini durante el desarrollo, puedes definir `GEMINI_API_KEY` mediante el panel de **Secrets** (o un archivo `.env` local excluido de Git siguiendo `.env.example`). Nunca subas claves reales al repositorio.

---

## 3. Almacenamiento local y copias de seguridad

- **Room**: historial de conversaciones, mensajes, documentos importados y memoria persistente.
- **DataStore**: preferencias de generación, voz, perfil de usuario y orden de respaldo.
- **Copia de seguridad local**: exporta y restaura archivos `.jarvis` desde **Ajustes → Copia de seguridad**.

No se requiere Firebase ni `google-services.json` para compilar o ejecutar la aplicación.

---

## 4. Permisos opcionales de Android

Desde **Control de dispositivo** puedes habilitar según necesites:
- **Asistente predeterminado**: invocación rápida mediante botón o gesto del sistema.
- **Servicio de accesibilidad**: acciones de pantalla y navegación bajo demanda del usuario.
- **Acceso a notificaciones**: lectura y resumen de avisos recientes.
- **Micrófono** (en tiempo de ejecución): modo voz en directo y activación por frase.

---

## 5. Compilación y pruebas

```bash
# Ejecutar pruebas unitarias JVM (Robolectric)
gradle :app:testDebugUnitTest --no-configuration-cache

# Compilar APK de depuración
gradle :app:assembleDebug
```

---

## 6. Secretos para GitHub Actions CI/CD

El flujo `.github/workflows/android.yml` ejecuta pruebas, compila el APK de depuración y genera releases firmados en tags `v*`. Configura estos **Repository secrets** en GitHub cuando uses CI/CD de publicación:

| Secret | Descripción | Uso |
|--------|-------------|-----|
| `DEBUG_KEYSTORE_BASE64` | Keystore estable de debug en base64 (`base64 -w 0 debug.keystore`) | Builds de Debug |
| `RELEASE_KEYSTORE_BASE64` | Keystore de producción en base64 | Releases firmados (`v*`) |
| `STORE_PASSWORD` | Contraseña de la keystore de release | Releases firmados |
| `KEY_PASSWORD` | Contraseña del alias de release | Releases firmados |
| `KEY_ALIAS` | Alias de firma en la keystore de release | Releases firmados |
