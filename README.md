# TTS Studio

Lector de texto a voz para Android: lectura por párrafos con cualquier motor TTS del sistema, navegador integrado con extracción de artículos, burbuja flotante, listas de artículos, exportación de audio MP3/WAV/M4A/OGG/OPUS, envío por Telegram y sincronización WebDAV.

## Versión 1.1

Optimización sin quitar opciones:

- Fuera dependencias sin uso en el código: Firebase AI y App Check, Retrofit, Moshi y su conversor, el interceptor de registro de OkHttp, la vista previa de Compose en producción y los iconos Compose duplicados.
- Fuera los complementos de Google Services y Secrets, que no se usaban.
- Compilación release minificada con recorte de recursos y PNG comprimidos, solo `arm64-v8a` y recursos en español e inglés.
- Copia de seguridad automática de Android desactivada.
- Firma de depuración automática en GitHub Actions cuando no hay clave de publicación, para que la APK release se genere siempre.

## Compilación

GitHub Actions compila la APK release en cada cambio en `main` y la publica como recurso de la release `apk-latest`. La APK verificada se deja en Dropbox `/dropbox/apk/`.

Autor: Ángel
