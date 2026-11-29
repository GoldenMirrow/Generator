# Generator 🎨

Aplicación Android que **genera imágenes con IA** a partir de una descripción de texto.
Elige un estilo artístico, una resolución, describe lo que imaginas y obtén tu
imagen en segundos.

Construida en Java puro, sin librerías externas, y potenciada por
[Pollinations.ai](https://pollinations.ai).

---

## ✨ Características

- 🧠 **Generación de imágenes por IA** a partir de texto (prompt).
- 🎨 **8 estilos artísticos**: Arte, Realista, Anime, Pixel, Cyberpunk, Acuarela,
  Boceto y Fantasía — cada uno añade un prefijo al prompt para orientar el resultado.
- 📐 **5 resoluciones predefinidas**: `512x512`, `768x768`, `1024x1024`, `768x1024`,
  `1024x768` (por defecto `1024x1024`).
- 💾 **Guardado local** de la imagen generada en `Pictures/Generated/`.
- 🌗 **Tema claro/oscuro** conmutable, persistido entre sesiones.
- 🖼️ **Fondo animado** con carrusel de imágenes de muestra.
- 📊 **Barra de progreso** que refleja el estado de la descarga.
- 🔢 **Contador de caracteres** en el campo de prompt.
- ⚡ Descarga con timeouts de 25 s para evitar bloqueos.
- ♻️ Gestión de memoria correcta (`Bitmap.recycle()`) al regenerar o salir.

---

## 🕹️ Cómo se usa

1. Abre **Generator**.
2. Escribe lo que quieres generar en el campo de texto
   (ej. *"un gato astronauta"*).
3. (Opcional) Toca un **estilo** para añadir su prefijo artístico.
4. Elige la **resolución** en el spinner.
5. Pulsa **Generar**.
6. Cuando aparezca la imagen, pulsa **Guardar** para almacenarla en tu galería
   (`Pictures/Generated/img_<fecha>.png`).
7. Usa el botón de tema para alternar entre **modo claro y oscuro**.

---

## 🧠 ¿Cómo funciona la generación?

La app no ejecuta un modelo de IA localmente. Envía el prompt a la API pública y
gratuita de **Pollinations.ai**:

```

GET https://image.pollinations.ai/prompt/<prompt-urlencoded>

```

El prompt final enviado es:

```

<estilo>+<prompt del usuario>+", resolution <W>x<H>"

```

Ejemplo real:

```

Input usuario: "un castillo flotante"
Estilo:        Fantasía
Resolución:    1024x1024

Prompt final → "fantasía, un castillo flotante, resolution 1024x1024"
URL         → https://image.pollinations.ai/prompt/fantas%C3%ADa%2C%20un%20castillo%20flotante%2C%20resolution%201024x1024

```

La respuesta es directamente un `Bitmap` que se muestra en pantalla.

> ⚠️ **Depende de un servicio externo.** Si Pollinations está caído o el prompt
> tarda más de 25 segundos, la app muestra un error.

---

## 📱 Requisitos

| Componente | Versión |
|------------|---------|
| Android    | 5.0 (API 21) o superior |
| Java       | 8 |
| Conexión   | **Internet obligatorio** para generar |
| Almacenamiento | Permiso de escritura (solo en Android ≤ 9) |

### Permisos usados

- `INTERNET` — para llamar a la API.
- `WRITE_EXTERNAL_STORAGE` — solo en Android ≤ 9 para guardar en `Pictures/`.
- En Android 10+ se usa el directorio privado de la app
  (`getExternalFilesDir(DIRECTORY_PICTURES)`), sin necesidad de permisos.

---

## 🚀 Instalación

### Opción A — Compilar el APK

```bash
git clone https://github.com/GoldenMirrow/Generator.git
cd Generator

# Con Gradle (recomendado)
./gradlew assembleDebug
# APK → app/build/outputs/apk/debug/app-debug.apk

# O con Ant (estructura heredada de Eclipse/ADT)
ant debug
# APK → app/build/bin/Generator-debug.apk

# Instalar en el dispositivo
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Opción B — Instalar el APK precompilado

1. Descarga el .apk desde Releases.
2. Habilita "Orígenes desconocidos" en Ajustes → Seguridad.
3. Toca el APK y sigue el instalador.

---

🗂️ Estructura del proyecto

```
Generator/
├── app/
│   └── src/main/
│       ├── java/com/miapp/ImagenGenerator/
│       │   ├── MainActivity.java     # Toda la lógica de la app
│       │   ├── Rotate.java           # Utilidad de rotación (legacy)
│       │   └── BuildConfig.java
│       ├── res/
│       │   ├── layout/main.xml       # UI principal
│       │   ├── drawable/             # img1–img6, iconos, botones
│       │   └── values/               # strings, styles
│       └── AndroidManifest.xml
├── build.gradle
├── settings.gradle
├── .gitignore
└── README.md
```

---

🛠️ Tecnologías

· Lenguaje: Java 8
· UI: Android Views clásicas (XML layouts, sin Jetpack Compose)
· Networking: HttpURLConnection nativo (sin OkHttp ni Retrofit)
· Imágenes: BitmapFactory + Bitmap.compress
· Persistencia: SharedPreferences (solo para el tema)
· Backend IA: Pollinations.ai — API pública, sin API key
· Concurrencia: Thread + Handler / runOnUiThread (sin corrutinas ni RxJava)

Cero dependencias externas de terceros. Solo el SDK de Android.

---

⚠️ Limitaciones conocidas

· Requiere conexión a Internet; no hay caché ni modo offline.
· No se guarda historial de imágenes generadas (solo la última en memoria).
· No hay control de timeout configurable (fijo en 25 s).
· No se valida el tamaño de la respuesta antes de decodificar el Bitmap
  (imágenes gigantes pueden consumir mucha RAM).
· El contador de caracteres muestra x/150 como referencia visual, pero no
  impone un límite estricto.
· Depende 100% de Pollinations.ai; si cambian su API o caen, la app no funciona.

---

🤝 Contribuir

Los issues y pull requests son bienvenidos.

```bash
git checkout -b feature/mi-mejora
git commit -m "feat: agrega X"
git push origin feature/mi-mejora
```

Luego abre un Pull Request describiendo el cambio.

Ideas para contribuir:

☐ Migrar a OkHttp + Coroutines.
☐ Añadir historial local con Room.
☐ Selector de modelo (Flux, Turbo) usando parámetros de Pollinations.
☐ Modo offline con imágenes de ejemplo.
☐ Compartir la imagen generada vía Intent.ACTION_SEND.

---

📄 Licencia

Distribuido bajo la licencia MIT. Consulta LICENSE para más detalles.

---

👤 Autor

Tu Nombre — @GoldenMirrow 

Hecho con ❤️ desde Termux, sin Android Studio.
