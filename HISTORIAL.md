# Historial completo de NavShield Pro

Bloqueador de anuncios para todo el teléfono, con
navegador sin anuncios integrado. Gratis, sin pagos y sin anuncios
propios. Proyecto de **Edgar Giovani Escamilla** (@_egxgio), hecho en
Java para Android.

## Cómo nació

Edgar estaba cansado de los anuncios que le salían en el teléfono y
decidió hacer su propia app para bloquearlos, en vez de depender de
servicios de otros. La app usa una VPN local: el filtro trabaja
dentro del teléfono, interceptando solo las consultas DNS y
bloqueando los dominios de anuncios y rastreadores. El filtro trabaja en el teléfono y no cambia la IP ni el país
(no es una VPN de otro país); las consultas permitidas van al DNS
elegido y las páginas/listas que se abren o actualizan salen a
internet como en cualquier navegador. Ver `PRIVACY.md`.

## Nombres y logo

- **BLOK by EGX** — nombre original. Logo: escudo dorado con la
  letra B sobre negro.
- **NavBLOK** (v2.6.1, 2026-12-23) — nuevo nombre sin EGX, para que
  se entendiera que también es navegador. Logo: el mismo escudo
  dorado, ahora con la letra N.
- **NavShield Pro** (v4.2, 2026-12-26) — **se cambió el nombre y el
  logo por recomendaciones**, para que se entienda de un vistazo que
  es un escudo que bloquea anuncios: "Shield" es escudo y el logotipo
  nuevo es un escudo dorado con AD tachado y un corte diagonal que
  representa el bloqueo, sobre negro con resplandor dorado.

En los tres renombres el paquete (`com.egxgio.sinanuncios`) y la
llave de firma nunca cambiaron: cada versión se instala encima de la
anterior conservando contador, ajustes y listas.

## Versión por versión

### v1.0 – v1.3 — el bloqueador nace

- Primera versión: VPN local que filtra solo DNS (UDP 53), bloquea
  dominios de anuncios y rastreadores y reenvía el resto al DNS
  elegido. Botón grande de encendido y contador de bloqueados.
- Lista de bloqueo embebida que creció hasta 114,937 dominios en
  v1.3 (fusión de listas públicas conocidas, deduplicada).
- Probada en el teléfono de Edgar: la prueba de bloqueo subió de
  77% a 97% (126 de 130), que es el techo de lo que el filtrado por
  DNS puede lograr.

### v2.0 — listas vivas y control

- Listas actualizables en línea, pausa de 5 minutos, registro en
  vivo de lo bloqueado y permitido, estadísticas por día, lista
  blanca, apps excluidas del bloqueo, DNS a elegir, encendido al
  reiniciar el teléfono y widget con estado y contador.

### v2.1 — fácil de usar

- Inicio ultra simple para quien la usa por primera vez, bienvenida
  de una pantalla y ajustes explicados en una línea.

### v2.2 — nombre BLOK by EGX

- Nuevo nombre **BLOK by EGX** y logo: escudo dorado con la letra B.

### v2.3 — bienvenida con la historia

- Bienvenida de primera instalación con la historia del proyecto,
  agradecimiento, Instagram @_egxgio y el lenguaje de programación.

### v2.4 — reiniciar contador

- Botón en Ajustes para poner el contador en cero, con confirmación.

### v2.5 — que nunca te deje sin internet (2026-12-23)

- Al cambiar de red (WiFi a datos o al revés) el túnel se
  reconstruye solo; antes podía quedar apuntando a la red anterior.
- Si ningún DNS responde, contesta error rápido y prueba servidores
  de respaldo en vez de dejar las apps esperando (fail-open).
- Vigilancia del túnel: si muere en silencio se reinicia, y si no
  puede, se apaga limpio y avisa.
- El estado encendido/pausado/apagado se guarda y se respeta.
- Aviso si Android tiene activo "Bloquear conexiones sin VPN".

### v2.5.1 — aviso falso y título cortado (2026-12-23)

- Corregido el aviso de DNS privado que salía aunque estuviera en
  Automático; ahora solo avisa si hay un servidor especificado.
- El título ya no se corta arriba en pantallas altas.

### v2.6 — interfaz nueva y navegador (2026-12-23)

- Interfaz más bonita: encabezado con logo, estado en píldora con
  color, botón principal dorado con anillo, contador en tarjeta,
  pestañas con íconos y tarjetas redondeadas.
- Nuevo navegador integrado gratuito: dirección/búsqueda,
  atrás/adelante/recargar, barra de progreso y bloqueo de anuncios
  y rastreadores dentro de las páginas, con contador propio.
- Descargas de archivos directos públicos al gestor del teléfono.

### v2.6.1 — nuevo nombre: NavBLOK (2026-12-23)

- Renombre a **NavBLOK** y logo con la letra N (ver "Nombres y
  logo"). Mismo paquete y llave: instala encima conservando todo.
- Navegador con modo privado y botón para borrar datos.
- Buscador a elegir (DuckDuckGo, Google o Bing) y anti-rastreo con
  cookies de terceros apagadas.

### v2.7 — complementos propios del navegador (2026-12-23)

- Complementos gratis hechos en la app, sin tienda: modo oscuro en
  páginas, quitar huecos de anuncios, velocidad de video, traducir
  la página y lector limpio. Interruptores guardados y reversibles.

### v3.0 — actualización, seguridad y DNS cifrado (2026-12-23)

- Actualización desde la app vía GitHub Releases: avisa, descarga e
  instala con permiso; nunca sola ni en silencio.
- Anti-phishing y anti-minería; DNS cifrado (DoH) opcional.

### v3.1 — navegador renovado y anti-salto (2026-12-23)

- Interfaz del navegador rediseñada tras el reporte de Edgar ("no
  parece interfaz de navegador"): barra de dirección redondeada con
  candado, micrófono, contador de pestañas y menú.
- Anti-salto: las apps que intentan saltarse el filtro con DNS
  directo quedan frenadas.

### v3.2 — anti-salto por IP y diagnóstico (2026-12-23)

- Regresión reportada: la prueba bajó de 97% a 15% en un navegador.
  Se corrigió con anti-salto por IPs conocidas y la lista activa en
  unión (embebida + actualizada, nunca encoge). Diagnóstico de
  listas en Ajustes para ver qué está activo de verdad.

### v3.3 — actualización de un toque (2026-12-23)

- Reporte: avisaba de actualización pero no se veía cómo bajarla.
  Botón de descargar e instalar visible en Inicio y en Ajustes.

### v3.4 — bloqueo completo, lista propia y aprendizaje (2026-12-23)

- Modo Bloqueo completo con las listas públicas más grandes,
  casinos y apuestas bloqueados, lista propia del usuario y
  aprendizaje local de dominios de anuncios (nada sale del teléfono).
- Fail-open reforzado: nunca dejar al usuario sin internet.
- Se quitó el descargador de videos a pedido de Edgar.

### v3.5 — anuncios rapidísimos (2026-12-23)

- En videos web del navegador: detecta el anuncio, lo silencia, lo
  acelera 8x y pulsa Saltar cuando aparece.

### v3.6 — bloqueo todavía más potente (2026-12-23)

- Bloqueo completo con HaGeZi Ultimate en unión con OISD big,
  AdGuard, StevenBlack, lista de casinos y lista propia: unos
  645,852 dominios. Bancos, redes y Draftea nunca se bloquean.

### v3.7 — ya no se apaga solo, Registro arreglado (2026-12-25)

- Auditoría tras el reporte de Edgar (detectó errores y el
  bloqueador se apagaba en automático con señal débil).
- Salud DNS por tiempo sostenido: unas consultas fallidas ya no
  apagan el bloqueador; espera la red y vuelve solo sin guardar un
  apagado que el usuario no pidió.
- Registro arreglado: el número ya no se parte ni se corta, la
  actividad reciente se guarda y la lista quedó alineada.
- Apagar Bloqueo completo baja a la lista ligera al instante y una
  actualización parcial ya no encoge la lista buena.

### v3.8 — anuncios de Draftea fuera, Draftea abre (2026-12-25)

- A pedido de Edgar ("sus anuncios"): los subdominios de anuncios y
  rastreo de Draftea se bloquean y Draftea sigue abriendo normal.

### v3.9 — interfaz nueva limpia, cifras completas (2026-12-25)

- Rediseño completo limpio en negro/dorado.
- Cifras que ya no se cortan: 15,764 y 100,000 se ven completos en
  Registro, Inicio, escudo del navegador y widget.

### v4.0 — pestañas, cookies, ahorro y pausa en notificación (2026-12-25)

- Ideas elegidas por Edgar de una lista numerada: avisos de cookies
  escondidos solos (nunca se pulsa Aceptar), tocar un sitio en el
  Registro para bloquearlo o permitirlo con Deshacer, datos y
  tiempo ahorrados estimados, pestañas de verdad con pantalla
  completa y subir archivos, y pausa desde la notificación.
- Interfaz combinada tipo app de tienda, negro/dorado.

### v4.1 — errores reportados en auditoría, corregidos (2026-12-26)

- Auditoría completa de la v4.0; se reportaron errores y esta
  versión los corrige: privado sin rastro, ya no enciende solo tras
  reiniciar si estaba pausado/apagado, "Esperando red" claro, más
  subdominios de anuncios bloqueados sin tumbar bancos ni Draftea,
  popups sin robar pantalla, phishing bloqueado al abrir directo,
  bloquear desde el Registro siempre funciona, listas que no
  encogen, contador que no pierde datos y actualización verificada.

### v4.2 — nuevo nombre NavShield Pro e interfaz de tienda (2026-12-26)

- **Se cambió el nombre y el logo por recomendaciones**: ahora es
  **NavShield Pro**, con logotipo nuevo de escudo dorado con AD tachado y
  el corte de bloqueo, para que se entienda que bloquea anuncios.
  Misma app, mismo paquete y llave: instala encima y conserva
  contador y ajustes.
- Interfaz nueva en toda la app (Inicio, Registro, Navegador y
  Ajustes): tarjetas grandes, esquinas suaves, barra inferior en
  píldora y títulos de sección, lista para publicar.
- Página de inicio del navegador: buscador grande redondeado,
  tarjeta Sitios top (YouTube, Facebook, Instagram, Wikipedia,
  TikTok, Amazon, Temu y Spotify) y tarjeta Estadísticas de
  protección con cifras reales (total, hoy, datos y tiempo
  ahorrados estimados y bloqueados en la sesión).
- Textos claros en toda la app: bloqueador de anuncios y navegador
  sin anuncios, gratis y sin anuncios propios.

### v4.2.1 — logos e íconos propios (2026-12-26)

- Sitios top con el logo de cada sitio dibujado por código, y
  anclados/favoritos con el logo real de cada página (letra de
  respaldo si el sitio no da logo; en privado no se muestran).
- Íconos vectoriales propios negro/dorado en todas las pantallas
  en vez de emojis, tipografía cuidada en Registro y en toda la
  app, y botones que ya no parten palabras (Navegador, Seguridad)
  ni cortan el botón APAGAR.

### v4.3 — video flotante y segundo plano (2027-01-01)

- **Cierre final (beta vc44)**: si el teléfono mata la app durante
  la pausa de 5 minutos, al vencer la pausa el bloqueador reanuda
  solo igual (antes esa ruta podía quedarse apagada hasta tocar
  ENCENDER); y al salir de «esperando red» también prueba el DNS
  cifrado, para redes que bloquean el DNS normal pero dejan el
  cifrado. Sin funciones nuevas.
- **Revisión dura de miércoles (beta vc43)**: los Service Workers
  de los sitios ya no esquivan el bloqueo (sus peticiones se juzgan
  igual que las de la página, sin registrar nada en incógnito);
  dominios con guión bajo, acentos o trucos en el enlace ya se
  juzgan en vez de pasar sin revisión; el destino escondido en
  respuestas DNS modernas (SVCB/HTTPS) también se juzga; más
  endpoints de DNS cifrado de otros navegadores frenados sin tocar
  sus sitios raíz; IPs locales escritas en formas raras se
  reconocen como red local; anuncios de video tipo VAST/preroll en
  el mismo sitio caen por ruta exacta; descargas desde sitios de
  seguridad/casino ni se confirman y más formatos peligrosos
  avisan fuerte; una lista truncada en el teléfono se detecta y se
  re-descarga sin esperar la semana, y el espacio para guardarla
  se mide de verdad; consultas que se perdían al cambiar de red
  ahora reintentan al instante; incógnito guarda su marca al
  instante para no dejar rastro si el teléfono mata la app;
  contador sin desbordar y fechas futuras que ya no inflan la
  semana; bienvenida que no reaparece al cerrarla con Atrás y
  notificaciones que se vuelven a pedir si el diálogo se cortó.
- **Revisión dura de martes (beta vc42)**: textos de bienvenida
  honestos (las consultas permitidas van al DNS que elijas);
  notificaciones se piden una sola vez; si otra VPN tomó el
  control, ENCENDER pide permiso en vez de apagar en silencio y
  avisa que Android solo permite una VPN; aviso de DNS privado
  también apagado y con botón al ajuste correcto; VPN siempre
  activa ya no pelea con Pausar/APAGAR y avisa en Inicio;
  listas automáticas solo con WiFi y reintentos con tope (no
  descargar cada 15 min para siempre); pausa con reloj movido
  no dura días y tras reiniciar en pausa reanuda sola; widget
  honesto tras reinicio y medianoche correcta en cambio de
  horario; Registro y top de dominios caducan de verdad a las
  24 horas; espera de red con backoff (menos batería); bóveda
  no pierde lo tecleado si hay error y avisa sin cortar
  usuario/sitio largos; contraseña copiada se limpia al salir;
  pestañas guardadas sin tokens; descargas sin filtrar tu
  sesión en redirecciones; favoritos no se muestran en
  incógnito y se avisa que las pestañas se recargan al salir;
  limpieza completa de datos web al reabrir; apps excluidas
  desinstaladas ya no quedan excluidas fantasma; actualización
  sin espacio lo dice claro; enlaces de otras apps y texto
  compartido abren en NavShield Pro; memoria baja suelta
  caché/miniaturas sin tumbar el túnel; captura/foto en
  Android 8-9 con permiso solo para esas versiones.
- **Revisión dura de lunes (beta vc41)**: al instalar encima el
  bloqueador revive solo y el widget ya no miente; historial y
  barra nunca guardan ni enseñan tu usuario/clave ni cambian de
  sitio por un @ en el enlace; rutas de anuncio por segmentos
  exactos (ya no se evaden con trucos en el enlace ni tumban
  artículos); bloqueo fuerte desde que la página empieza a cargar,
  con WebSocket y precargas de redes de anuncios frenados y
  subdominios tipo adserver del propio sitio bloqueados; tu lista
  blanca manda también contra CNAME; una pausa corrupta ya no es
  eterna ni se extiende con doble toque; datos guardados enormes
  o corruptos no congelan la app; captura sin doble toque ni
  huérfanos en galería; letra grande del sistema ya no corta las
  cifras; teclado ya no tapa las barras; pantalla dividida con
  diálogos a la medida de la ventana; actualización semanal de
  listas solo con WiFi también en instalaciones que ya la tenían;
  y el actualizador acepta correcciones con el mismo nombre de
  versión si el número interno es mayor.
- **Revisión dura de domingo (beta vc40)**: una página ya no puede
  mandarte sin cifrar ni a tu red local (router) por redirección;
  el anti-rebinding cubre IPs escondidas y respuestas DNS rotas;
  casino bloqueado también por DNS aunque una descarga falle; el
  DNS cifrado ya no se degrada a claro por un solo error del
  servidor; incógnito no deja Service Workers nuevos; un anuncio
  en un marco ya no puede fingir un video ni disparar avisos;
  Atrás en Inicio ya no oscila; el servicio de video se apaga al
  navegar fuera o al terminar; la pausa de 5 minutos reanuda con
  pantalla apagada; la bóveda se bloquea de verdad a los 2
  minutos; la captura completa ya no congela la app; menos
  batería (guardado espaciado, listas solo con WiFi) y bienvenida
  con Empezar siempre visible.

- **Video ya no se pausa solo (beta vc39)**: la app ya no pide el
  foco de audio en primer plano (se lo robaba al reproductor y el
  video se pausaba solo); solo al pasar a segundo plano. Anuncio
  solo con marca visible en su reproductor, latidos del
  reproductor sin bloquear y poda de anuncios solo en el endpoint
  del reproductor con respuesta JSON.
- **Navegador firme (beta vc39)**: motor de pestaña muerto se
  reabre en su página sin cerrar la app, atrás/recargar sin blanco,
  enlaces a otra app con respaldo web, http público sube a https
  con red local permitida, DRM sin diálogo falso, errores HTTP con
  aviso sin pisar la página, incógnito con almacenamiento temporal
  de sesión y barra que entiende `//sitio.com`, `sitio.com.`,
  `localhost:8080` e IP local.
- Pantalla flotante (picture-in-picture) al salir de la app con un
  video sonando en el navegador, y a mano desde el menú del
  navegador; en flotante solo se ve el video, sin barras.
- El video sigue sonando en segundo plano y con la pantalla
  apagada, sin anuncios, con notificación y botón Detener (en
  privado el aviso es genérico). Interruptor en Complementos.
- Bloqueo fuerte del navegador: anuncios que aparecen tras cargar
  retirados, ventanas emergentes no pedidas frenadas, anuncios
  superpuestos cerrados y rutas de anuncios conocidas bloqueadas
  aunque vengan del propio sitio, sin tocar el video.
- Anuncios de video: limpieza de los anuncios dentro de los datos
  del reproductor web antes de reproducirse, con silencio + 8x +
  Saltar automático como red de seguridad si alguno se escapa.
- Pestañas en tarjetas con vista previa de la página, logo, título
  y dominio (en privado sin título ni imagen), y Registro simple
  con el detalle técnico oculto tras «Ver detalle».
- Flotante y segundo plano corregidos tras probarse en el teléfono
  de Edgar: todo se prepara al sonar el video y, si el teléfono
  tiene apagada la pantalla flotante para la app, se guía al ajuste.
- Historial con buscador y borrado uno por uno/todo; Incógnito
  reforzado y claro; DNS cifrado encendido con respaldo fail-open
  para que el proveedor no vea los sitios buscados; captura de
  página completa para guardar/compartir; contraseñas locales
  opcionales cifradas con huella/PIN y sin nube; modo noche
  programado; aviso si una página parece falsa antes de meter
  contraseña; privacidad y créditos de listas documentados.
- Interfaz pulida nivel tienda**: Inicio, Navegador, Registro,
  Ajustes, Complementos, historial, Incógnito, bóveda y pestañas
  limpios y ordenados en negro/dorado, tarjetas, íconos propios sin
  emojis, letra que se achica sola para no partir ni cortar palabras
  y secciones desplegables cerradas. Captura completa y Contraseñas
  también están en Complementos.
- Seguridad reforzada tras testeo de ataques pedido por Edgar:
  respuestas DNS validadas contra suplantación, CNAME a rastreadores
  y rebinding a red local frenados, nombres locales sin filtrar,
  listas sin poder tumbar sufijos públicos, actualización solo con
  APK exacto y misma firma, descargas con confirmación, permisos
  web negados por origen, WebRTC/portapapeles de páginas frenados,
  bóveda que se bloquea al salir y Registro borrable de 24 horas.

- **Arranque corregido**: la app abre al instante aunque la lista
  sea grande o un dato guardado venga raro; las listas cargan en
  segundo plano y el navegador se prepara al abrir su pestaña.
  Si algo opcional falla, la app abre igual y tu internet no se corta.

- **No se apaga solo y nada encimado**: si tu teléfono cierra el
  bloqueador en segundo plano, al reabrir la app se enciende otra
  vez solo (nunca si tú lo apagaste). El navegador ya no cierra la
  app si una página pesada tumba su motor: esa pestaña se reabre.
  Inicio más compacto: el contador se ve completo, y ninguna
  pantalla se ve cortada ni encimada al desplazar.

- **Barra limpia en el navegador**: en la página de inicio, pestaña
  nueva e incógnito la barra se ve limpia con su texto guía, sin
  direcciones internas raras. Las estadísticas de la página de
  inicio se ven completas al desplazar y el buscador ya no corta
  su texto guía.

- **El navegador no te saca**: abrir sitios desde Sitios top ya no
  cierra la app; si una página falla, se queda en su pestaña con
  aviso y Reintentar, y el bloqueador sigue vivo. "Encendiendo…"
  reintenta solo cada pocos segundos hasta pasar a Bloqueando.

## Lo que nunca ha hecho

- No es VPN de otro país: no cambia tu IP ni tu ubicación.
- No quita anuncios dentro de apps oficiales que los sirven desde
  su propio dominio (eso no se puede por DNS sin tumbar la app).
- No vende nada, no tiene pagos ni anuncios propios ni rastreo
  propio. Lo que guardas queda en tu teléfono; lo que abres o
  actualizas sale a internet como en cualquier navegador.

Proyecto de Edgar Giovani Escamilla (@_egxgio).
