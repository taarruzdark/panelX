# PanelX — guía de instalación y uso

[English](en.md) · [Türkçe](tr.md) · [Deutsch](de.md) · [Français](fr.md) · **Español**

PanelX convierte una tableta Android en un panel táctil para tu Mac. Tiene dos partes: **PanelX para Mac** (una app
que ejecuta un pequeño servicio en segundo plano) y **PanelX para Android** (el propio panel). Se comunican
directamente por tu red local o por un cable USB.

## Contenido

1. [Qué necesitas](#1-qué-necesitas)
2. [Instalar PanelX en el Mac](#2-instalar-panelx-en-el-mac)
3. [Conceder los permisos de macOS](#3-conceder-los-permisos-de-macos)
4. [Instalar la app de la tableta](#4-instalar-la-app-de-la-tableta)
5. [Vincular la tableta](#5-vincular-la-tableta)
6. [Páginas y widgets](#6-páginas-y-widgets)
7. [Los widgets en detalle](#7-los-widgets-en-detalle)
8. [Vídeos y Enviar a la tableta](#8-vídeos-y-enviar-a-la-tableta)
9. [Sesiones de IA, cuotas y respuestas desde la tableta](#9-sesiones-de-ia-cuotas-y-respuestas-desde-la-tableta)
10. [La página de administración](#10-la-página-de-administración)
11. [Actualizaciones](#11-actualizaciones)
12. [Idiomas](#12-idiomas)
13. [Solución de problemas](#13-solución-de-problemas)
14. [Desinstalación](#14-desinstalación)
15. [Privacidad](#15-privacidad)

## 1. Qué necesitas

- Un Mac con macOS 11 Big Sur o posterior (Apple Silicon o Intel). Nada más: PanelX trae su propio Python.
- Una tableta con Android 7 o posterior. Las pantallas grandes (10" o más) son las mejores; funciona en horizontal y
  en vertical.
- Ambos en la misma red wifi, o un cable USB para una conexión por cable.

La compatibilidad con Windows está prevista; hoy el lado del ordenador compatible es la app de Mac.

## 2. Instalar PanelX en el Mac

1. Abre la [última versión](https://github.com/taarruzdark/panelX/releases/latest) y descarga **PanelX-x.y.z.dmg**.
2. Abre la imagen de disco y arrastra **PanelX** a **Aplicaciones**.
3. Abre PanelX desde Aplicaciones. PanelX aún no está notarizado por Apple, así que la primera vez macOS puede negarse
   a abrirlo: haz clic derecho (o Control-clic) en la app, elige **Abrir** y luego **Abrir** de nuevo. En versiones
   recientes de macOS quizá tengas que usar **Ajustes del Sistema › Privacidad y seguridad › Abrir igualmente**.
4. En el primer arranque, PanelX instala su servicio en segundo plano y abre la **página de administración** en el
   navegador (`http://127.0.0.1:8766`). El servicio se inicia solo cada vez que inicias sesión.

PanelX no tiene ventana ni icono en el Dock. Para volver a la página de administración, abre la app de nuevo.

## 3. Conceder los permisos de macOS

La página de administración empieza con una breve **Configuración**. Cada paso tiene un botón que lanza la solicitud
de macOS; en cuanto la permites, la página avanza sola.

| Permiso | Se muestra como | Para qué |
| --- | --- | --- |
| **Accesibilidad** | PanelX | Las teclas de la Touch Bar y **Bloquear** envían atajos de teclado a la app en primer plano. |
| **Automatización › System Events** | PanelX | Teclas de la Touch Bar y **Modo oscuro**. |
| **Automatización › Música / Spotify** | PanelX | Se pide la primera vez que suena algo: muestra y controla la pista. |
| **Red local** | PanelX | Permite que las tabletas encuentren el Mac por wifi. |

Si pulsaste **No permitir** por error, abre **Ajustes del Sistema › Privacidad y seguridad**, busca la lista
(Accesibilidad, Automatización, Red local) y activa **PanelX**.

## 4. Instalar la app de la tableta

1. En la tableta, abre la página de versiones y descarga **PanelX-x.y.z.apk** (o cópiala desde el Mac; el DMG también
   la incluye como `PanelX.apk`).
2. Abre el archivo. Android pide permitir instalaciones desde esta fuente (navegador o gestor de archivos): permítelo
   una vez y toca **Instalar**.
3. Abre **PanelX**. Funciona a pantalla completa y mantiene la pantalla encendida mientras está abierta.

Si antes instalaste una versión de desarrollo firmada con otra clave, Android rechaza la actualización: desinstala
una vez el PanelX antiguo e instala la APK de la versión.

## 5. Vincular la tableta

Al vincular, la tableta recibe su propia clave para este Mac. Los códigos caducan a los dos minutos y sirven una sola
vez.

**Con la cámara (wifi):**
1. En la página de administración del Mac, en **Dispositivos**, haz clic en **Crear código**. Aparece un código QR.
2. En la tableta, toca el botón de ajustes (abajo a la derecha) o mantén pulsado el reloj, abre **Ordenadores** y
   elige **Escanear código QR**. Apunta la cámara a la pantalla del Mac y toca **Vincular**.

**Sin cámara:** copia la **Clave de vinculación wifi** que aparece bajo el código QR y pégala en el campo de la
pantalla **Ordenadores** de la tableta.

**Por USB:** conecta la tableta, ejecuta `adb reverse tcp:8767 tcp:8767` en el Mac y escribe el código de ocho
cifras en la tableta.

Vincula varios ordenadores si quieres y cambia entre ellos en la pantalla **Ordenadores** o con el widget
**Ordenadores**. Para quitar una tableta, usa **Quitar** junto a ella en la página de administración.

## 6. Páginas y widgets

- **Desliza** a izquierda y derecha para cambiar de página; los puntos de abajo indican dónde estás.
- Abre **Ajustes › Páginas** (botón de ajustes abajo a la derecha, o mantén pulsado el reloj) para editar:
  - **Arrastra** un widget para moverlo y **tira de su esquina inferior derecha** para cambiar su tamaño. Cada página
    es una cuadrícula de 12 × 6 y los widgets nunca se solapan. Los cambios se guardan al momento.
  - **Añadir widget** muestra el catálogo; toca uno para colocarlo.
  - Toca un widget para ver sus **Ajustes** (ciudades de los relojes mundiales, lugar para el tiempo y la calidad del
    aire, fecha de la cuenta atrás).
  - **Nueva página** empieza vacía o desde una plantilla: Inicio, Sistema, Escritorio, Multimedia, Hogar inteligente,
    IA, Control, Tiempo, Mac, El tiempo, Centro de control, Desarrollador. **Renombrar**, **Adelantar / Mover al
    final**, **Aplicar plantilla** y **Eliminar página** gestionan las páginas.
- Con la tableta en vertical, los widgets se apilan en orden de lectura.

## 7. Los widgets en detalle

**Tiempo:** reloj (con la batería del ordenador debajo), reloj analógico, reloj de palabras, relojes mundiales,
calendario, sol y luna (arco del día, amanecer/atardecer, fase lunar; calculados en la tableta), progreso del tiempo,
cuenta atrás, temporizador rápido, Pomodoro, cronómetro.

**Ordenador:**
- Indicadores de **CPU, GPU, memoria y disco**, gráficos de CPU y red, **Hardware** (barras de uso con historial,
  presión de memoria, batería, tiempo encendido), procesos, volúmenes, contenedores Docker, baterías de dispositivos
  (teclados, ratones de Apple, AirPods).
- **Batería del Mac:** carga, tiempo restante o hasta llenarse, potencia, adaptador, ciclos y salud.
- **Touch Bar:** teclas que siguen a la app en primer plano en el Mac (navegadores, Finder, editores de código,
  terminales, apps de chat, Música, Spotify, Keynote; teclas del sistema para el resto), con el volumen a la derecha.
- **Accesos rápidos:** modo oscuro, micrófono activado/silenciado, mantener despierto, apagar pantalla, bloquear.
- **Reproduciendo:** la pista de Música o Spotify con portada, progreso desplazable, anterior/reproducir/siguiente y
  volumen.
- **Apps abiertas:** las apps abiertas del Mac con sus iconos; toca una para traerla al frente.
- **Atajos:** las apps que activas en la página de administración. **Volumen:** control deslizante del Mac.
- **Repositorios Git:** rama, cambios, conflictos, adelante/atrás y último commit de las carpetas que añadas en la
  página de administración.

**IA:** sesiones, cuota restante, uso de hoy y de la semana.

**Personal:** nota, lista de tareas, contador, ejercicio de respiración, batería de la tableta, título.

**Tiempo, datos y hogar:** el tiempo (ahora, por horas, 7 días), calidad del aire, valores de webhook,
Home Assistant.

## 8. Vídeos y Enviar a la tableta

El widget **Vídeo** reproduce:
- vídeos de la tableta (**Elegir en la tableta**),
- vídeos de la carpeta de PanelX del Mac (`~/Movies/PanelX`), en streaming sin copiarlos,
- vídeos, listas, Shorts de YouTube y enlaces `youtu.be`, dentro del widget,
- direcciones de vídeo directas (MP4, HLS…); otras páginas web se abren en el navegador.

**Enviar a la tableta** (página de administración › Fuentes de vídeo) reproduce algo en la tableta al momento:
- pega un vídeo de YouTube, una lista de YouTube o una dirección de vídeo y haz clic en **Reproducir en la tableta**,
- elige un archivo de vídeo en el Mac y haz clic en **Subir y reproducir** (se copia en la carpeta de vídeos), o
- haz clic en **Reproducir en la tableta** junto a un enlace guardado o un vídeo de la carpeta.

La tableta pasa a la página que tiene el widget Vídeo. Si ninguna página lo tiene, se abre un reproductor a pantalla
completa; ciérralo con ✕.

## 9. Sesiones de IA, cuotas y respuestas desde la tableta

- **Sesiones de IA** lista las sesiones abiertas de Claude Code y Codex: **Trabajando**, **Esperando respuesta** (te
  necesita: un permiso o una pregunta) o **Terminado**. Cuando una empieza a esperar, la tableta suena y muestra un
  aviso; la línea del reloj indica cuántas esperan.
- **Cuota restante** muestra el uso restante de Claude y Codex en las ventanas de 5 horas y semanal, con la hora de
  reinicio; se actualiza cada minuto y no gasta tokens.
- **Uso de IA** suma los tokens de hoy y de los últimos siete días a partir de los registros locales de las
  herramientas.
- **Responder desde la tableta** (Claude Code): en la página de administración, en **Responder a Claude Code desde la
  tableta**, haz clic en **Instalar**. Cuando el Mac lleva un minuto inactivo, las preguntas de permiso aparecen en la
  tableta como **Permitir / Rechazar**, y los turnos terminados como una tarjeta de respuesta. En cuanto vuelves a usar
  el Mac, el terminal retoma el control. Reinicia las sesiones abiertas de Claude Code tras instalar. **Quitar** retira
  los hooks.

## 10. La página de administración

Abre PanelX (o `http://127.0.0.1:8766`). Secciones: **Configuración** (permisos), **Ordenador** y **Dispositivos**
(vinculación, quitar tabletas), **Atajos**, **Fuentes de vídeo** (Enviar a la tableta, enlaces guardados),
**Tarjetas de webhook**, **Actualizaciones**, **Repositorios Git**, **Responder a Claude Code desde la tableta**,
**Home Assistant**. El menú de idioma está en la barra lateral.

## 11. Actualizaciones

PanelX comprueba las versiones de este proyecto un minuto después de arrancar y cada seis horas. Solo instala, en
segundo plano, versiones cuya firma puede verificar. La tableta recibe su actualización del Mac: aparece un botón
**Actualizar tableta** en la barra de ajustes de la tableta y Android pide confirmación. En **Actualizaciones** de la
página de administración puedes **Comprobar ahora** o desactivar la comprobación y la instalación automáticas.

## 12. Idiomas

PanelX habla English, Türkçe, Deutsch, Français y Español. Por defecto, cada lado sigue el idioma de su dispositivo.
Cámbialo en la tableta en **Ajustes › Idioma** y en el Mac en la barra lateral de la página de administración.

## 13. Solución de problemas

| Problema | Qué probar |
| --- | --- |
| macOS no abre PanelX | Clic derecho › **Abrir**, o **Ajustes del Sistema › Privacidad y seguridad › Abrir igualmente**. |
| La tableta no encuentra el Mac | ¿Misma red wifi? Permite **Red local** para PanelX; las redes de invitados o con «aislamiento de clientes» impiden que los dispositivos se vean. Prueba por USB. |
| Código de vinculación rechazado | Los códigos duran dos minutos y sirven una vez: crea uno nuevo. |
| Las teclas de la Touch Bar o Bloquear no hacen nada | Permite **Accesibilidad** y **Automatización › System Events** para PanelX. |
| Reproduciendo se queda vacío | Solo se admiten Música y Spotify; permite **Automatización** cuando se pida. |
| La cuota no muestra datos | Claude Code / Codex deben estar instalados y con sesión iniciada en este Mac. |
| La actualización de la tableta dice «firmada con otra clave» | Desinstala una vez PanelX en la tableta, instala la APK de la versión y vuelve a vincular. |
| La página de administración no se abre | Abre PanelX de nuevo. Registros: `~/Library/Logs/PanelX/`. |

## 14. Desinstalación

Ejecuta **PanelX Kaldır.command** («Desinstalar PanelX») desde la imagen de disco; hace las preguntas en turco:
escribe `e` para sí. Quita los hooks de Claude Code, el servicio en segundo plano, los archivos de la app y los
registros, y pregunta si conservar las vinculaciones (`~/.yerel-panel`). Después mueve PanelX a la Papelera. En la
tableta, desinstala la app como siempre.

## 15. Privacidad

Sin cuenta, sin nube, sin analíticas. La tableta solo habla con los ordenadores vinculados, por TLS con certificado
fijado o por USB. El Mac solo se conecta a internet para buscar actualizaciones en GitHub y, si los añades, para los
widgets del tiempo y de calidad del aire (Open-Meteo) y las portadas de Spotify. Los componentes de terceros y sus
licencias están en [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md).
