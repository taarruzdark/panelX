<p align="center">
  <img src="packaging/brand/panelx-1024.png" width="112" alt="Icono de PanelX">
</p>

<h1 align="center">PanelX</h1>

<p align="center"><b>El mando de tu Mac, en la tableta de tu escritorio.</b></p>

<p align="center"><sub>PanelX se llamaba Kumanda hasta la versión 0.18.0.</sub></p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.tr.md">Türkçe</a> · <a href="README.de.md">Deutsch</a> · <a href="README.fr.md">Français</a> · <b>Español</b>
</p>

<p align="center">
  <a href="https://github.com/taarruzdark/panelX/releases/latest"><img src="https://img.shields.io/github/v/release/taarruzdark/panelX?label=versi%C3%B3n" alt="Última versión"></a>
  <img src="https://img.shields.io/badge/macOS-11%2B-black" alt="macOS 11+">
  <img src="https://img.shields.io/badge/Android-7%2B-3ddc84" alt="Android 7+">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-MIT-blue" alt="Licencia MIT"></a>
</p>

PanelX convierte una tableta Android antigua en un panel táctil para tu Mac: indicadores del sistema en directo,
una Touch Bar que sigue a la app que estás usando, tus sesiones de Claude Code y Codex con su cuota restante, teclas
multimedia, atajos, relojes, temporizadores y mucho más. Todo se queda en tu propia red: la tableta solo habla con
el Mac con el que está vinculada, mediante una conexión cifrada.

![Inicio: reloj, indicadores, cuotas de IA, atajos y la Touch Bar](docs/images/home.png)

## ✨ La Touch Bar vuelve a tu escritorio

¿Recuerdas la Touch Bar de los MacBook Pro anteriores? PanelX la recupera como una franja ancha en la tableta, y
funciona igual: **las teclas cambian solas según la app que está en primer plano en tu Mac.** En Safari tienes
Atrás, Adelante, Recargar y Nueva pestaña; en Terminal, Limpiar, ^C y el comando anterior; en Música la franja se
convierte en un mando multimedia. Las teclas de volumen se quedan a la derecha, como en la original.

| App en primer plano | Teclas en la tableta |
| --- | --- |
| Safari, Chrome, Firefox, Edge, Brave, Arc, Opera | ![Teclas del navegador](docs/images/touchbar-safari.png) |
| Finder | ![Teclas del Finder](docs/images/touchbar-finder.png) |
| VS Code, Cursor, Zed, Windsurf | ![Teclas del editor de código](docs/images/touchbar-code.png) |
| Terminal, iTerm2, Ghostty, Warp | ![Teclas del terminal](docs/images/touchbar-terminal.png) |
| Claude, ChatGPT, Codex | ![Teclas de chat](docs/images/touchbar-claude.png) |
| Música, Spotify | ![Teclas multimedia](docs/images/touchbar-music.png) |
| Keynote, PowerPoint | ![Teclas de presentación](docs/images/touchbar-keynote.png) |
| Cualquier otra app | ![Teclas del sistema](docs/images/touchbar-system.png) |

- **Al instante:** la franja cambia en cuanto cambias de app, sin configurar nada por app.
- **Segura por diseño:** la tableta nunca envía códigos de tecla en bruto ni scripts. Elige una tecla de la lista
  que le dio el Mac, y la tecla solo actúa si la misma app sigue en primer plano.
- **En cualquier página:** la Touch Bar es un widget; colócala a lo ancho en la parte inferior de cualquier página.

## 🤖 Tus sesiones de IA a la vista y al alcance

![Página de IA: una solicitud de permiso respondida desde la tableta](docs/images/ai.png)

- **Sesiones:** cada sesión abierta de Claude Code y Codex, marcada como *trabajando* o *esperando respuesta*.
  Cuando una empieza a esperar, la tableta suena y muestra un aviso.
- **Responde desde la tableta:** cuando te alejas del Mac, las preguntas de permiso de Claude Code aparecen en la
  tableta como **Permitir / Denegar**, y los turnos terminados como una tarjeta de respuesta donde eliges una
  respuesta o escribes la tuya. En cuanto vuelves al teclado, el terminal retoma el control.
- **Cuota restante:** el uso restante de Claude y Codex en las ventanas de 5 horas y semanal, actualizado cada
  minuto, con el tiempo hasta cada reinicio. Lee los valores que informan las propias herramientas y no gasta
  tokens.

## 🧩 Páginas y widgets

Desliza entre páginas. Cada página es una cuadrícula de 12 × 6 que organizas en la propia tableta: arrastra para
mover, tira de la esquina para cambiar el tamaño y elige entre 46 widgets o plantillas listas.

<table>
  <tr>
    <td><img src="docs/images/system.png" alt="Página Sistema"></td>
    <td><img src="docs/images/mac.png" alt="Página Mac"></td>
  </tr>
  <tr>
    <td align="center">Sistema: CPU, red, memoria y hardware</td>
    <td align="center">Mac: procesos, Docker, volúmenes, volumen de sonido y multimedia</td>
  </tr>
  <tr>
    <td><img src="docs/images/time.png" alt="Página Tiempo"></td>
    <td><img src="docs/images/editor.png" alt="Editor de páginas"></td>
  </tr>
  <tr>
    <td align="center">Tiempo: reloj de palabras, relojes mundiales, calendario, cuenta atrás, temporizador</td>
    <td align="center">Organiza páginas y widgets directamente en la tableta</td>
  </tr>
  <tr>
    <td><img src="docs/images/weather.png" alt="Página del tiempo"></td>
    <td><img src="docs/images/nowplaying.png" alt="Tarjeta Reproduciendo"></td>
  </tr>
  <tr>
    <td align="center">El tiempo: ahora, las próximas horas y la semana, con amanecer y atardecer</td>
    <td align="center">Reproduciendo: portada, progreso y controles para Música y Spotify en el Mac</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/controls.png" alt="Página Centro de control"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Centro de control: accesos rápidos, batería del Mac, reproduciendo, volumen, sol y luna</td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/images/developer.png" alt="Página Desarrollador"></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Desarrollador: uso de IA de la semana, repositorios Git, apps abiertas y cuota restante</td>
  </tr>
</table>

| Grupo | Widgets |
| --- | --- |
| Tiempo | Reloj, reloj analógico, reloj de palabras, relojes mundiales, calendario, sol y luna, progreso del tiempo, cuenta atrás, temporizador rápido, Pomodoro, cronómetro |
| Ordenador | Indicadores circulares (CPU, GPU, memoria, disco), gráficos de CPU y red, memoria y volúmenes, hardware, procesos, volumen de sonido, contenedores Docker, baterías de dispositivos, batería del Mac, accesos rápidos (modo oscuro, micrófono, mantener despierto, apagar pantalla, bloquear), ordenadores, atajos, apps abiertas (con sus propios iconos), repositorios Git, reproduciendo, vídeo, Touch Bar |
| IA | Sesiones de Claude Code y Codex, cuota restante, uso de hoy y de la semana |
| Personal | Nota, lista de tareas, contador, ejercicio de respiración, batería de la tableta, título |
| Tiempo, datos y hogar | El tiempo (ahora, por horas, 7 días, amanecer y atardecer), calidad del aire, valores de webhook, Home Assistant |

También: vídeos desde la tableta, desde una carpeta del Mac (en streaming, nunca copiados), vídeos y listas de
YouTube dentro del widget, o cualquier dirección de vídeo. **Enviar a la tableta**, en la página de administración
del Mac, reproduce al momento en la tableta un enlace, una lista o un archivo elegido allí; varios ordenadores vinculados entre los que cambiar; y cinco idiomas (English, Türkçe, Deutsch,
Français, Español).

## 🚀 Instalación

📖 **Guía completa de instalación y uso:** [docs/guide/es.md](docs/guide/es.md) (vinculación, todos los widgets, Enviar a la tableta, solución de problemas, desinstalación).


1. Descarga **PanelX-x.y.z.dmg** de la [última versión](https://github.com/taarruzdark/panelX/releases/latest),
   arrastra **PanelX** a Aplicaciones y ábrelo. Lleva su propio Python, así que no necesitas nada más.
2. La página de configuración te guía por los permisos de macOS (Accesibilidad y Automatización, que aparecen como
   **PanelX**) y avanza sola en cuanto concedes cada uno.
3. Instala **PanelX-x.y.z.apk** en la tableta (Android 7 o posterior) y vincúlala escaneando el código QR de la
   página de configuración.

PanelX se ejecuta en segundo plano y se inicia al iniciar sesión. Vuelve a abrir la app cuando quieras la página
de administración.

> PanelX aún no está notarizado por Apple. Si macOS se niega a abrirlo la primera vez, haz clic derecho en la app,
> elige **Abrir** y confirma.

## 🔄 Actualizaciones automáticas

PanelX sigue las versiones publicadas de este repositorio. El Mac comprueba un minuto después de arrancar y cada
seis horas, verifica la firma Ed25519 y los resúmenes de los archivos de cada versión, y se actualiza en segundo
plano. La tableta nunca se conecta a internet: recibe el nuevo APK del Mac y lo instala cuando lo confirmas. La
comprobación y la instalación se pueden desactivar en **Actualizaciones**, en la página de administración.

## 🔒 Privacidad

- Sin cuenta, sin nube, sin analíticas. La tableta y el Mac hablan directamente por tu red local (TLS con
  certificado fijado) o por USB.
- El Mac solo se conecta a internet para comprobar actualizaciones en GitHub y, si añades un widget del tiempo,
  para la previsión de la ciudad elegida en [Open-Meteo](https://open-meteo.com) (sin cuenta ni clave). Las portadas
  de Spotify vienen del servidor de imágenes de Spotify. Ninguna de estas peticiones lleva datos sobre ti.
- La vinculación usa un código o QR de un solo uso que caduca a los dos minutos; cada tableta se puede quitar en
  cualquier momento.

## 🛠️ Compilar desde el código

La guía para desarrolladores (en turco) cubre el agente, la compilación de Android sin Gradle, el empaquetado y el
flujo de publicación: [docs/GELISTIRME.md](docs/GELISTIRME.md). En resumen:

```bash
packaging/macos/build.sh   # PanelX.app, DMG y ZIP en dist/
android/build.sh           # APK de la tableta (requiere JDK, SDK de Android 35 y ZXing core)
```

Las versiones las compila GitHub Actions cuando se envía una etiqueta `v*`.

## Licencia

[MIT](LICENSE). La app de Mac incluye un entorno de Python y algunos paquetes de Python, y la app de la tableta
incluye ZXing; cada uno conserva su propia licencia. La lista completa, con licencias y fuentes, está en
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Mac, Touch Bar y otros nombres de productos de Apple son marcas de Apple Inc.; Claude es una marca de Anthropic;
Codex y ChatGPT son marcas de OpenAI. PanelX es un proyecto independiente y no está afiliado a ninguna de ellas.
