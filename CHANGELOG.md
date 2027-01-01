# Cambios

## v4.3 (2027-01-01) — video flotante, segundo plano y bloqueo fuerte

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
- **Video ya no se pausa solo**: corregida la causa de que un video
  web se pausara sin tocar nada (la app pedía el foco de audio en
  primer plano y se lo robaba al reproductor). Ahora el foco solo se
  pide al pasar a segundo plano, una pérdida corta de foco no pausa
  y al volver se reanuda; el anuncio solo se acelera/silencia con
  marca visible en su propio reproductor, sin tocar el video
  principal en caso de duda, y los latidos del reproductor ya no se
  bloquean.
- **Navegador más firme**: si el motor de una pestaña muere, esa
  pestaña se reabre en su misma página sin cerrar la app; atrás ya
  no cae en página en blanco, recargar en inicio recarga inicio, los
  enlaces a otra app con página de respaldo abren esa página, todo
  sitio público sube a conexión segura (la red local de tu casa
  sigue abriendo), el video protegido con DRM reproduce sin diálogo
  falso, y los errores del sitio avisan sin pisar su página.
- **Incógnito y barra**: incógnito ya no rompe sitios que necesitan
  almacenamiento temporal de sesión (se sigue borrando al salir), y
  la barra entiende direcciones como `//sitio.com`, `sitio.com.`,
  `localhost:8080` y la IP de tu router sin mandarlas al buscador.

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

- **Pantalla flotante**: si sales de la app con un video sonando en
  el navegador, queda en ventana flotante sobre tus otras apps.
  También a mano desde el menú del navegador: **Pantalla flotante**.
- **Sigue sonando en segundo plano**: con la pantalla apagada o en
  otra app, el video sigue sin anuncios, con aviso en la
  notificación y botón **Detener**. En modo privado el aviso no
  dice qué video es. Se apaga en Complementos: **Video flotante y
  en segundo plano**.
- **Bloqueo fuerte del navegador**: retira anuncios que aparecen
  después de cargar, frena ventanas emergentes que no pediste,
  cierra anuncios superpuestos en videos y bloquea rutas de
  anuncios conocidas aunque vengan del propio sitio (el video en
  sí nunca se toca). La pausa y APAGAR lo gobiernan igual.
- **Anuncios de video fuera**: el navegador también limpia los
  anuncios que vienen dentro de los datos del propio reproductor
  web, antes de que se reproduzcan, y bloquea sus rutas de
  anuncios conocidas. Si alguno se escapa, queda la red de
  seguridad: silencio, velocidad 8x y Saltar automático.
- **Pestañas en tarjetas**: vista previa de cada página, logo y
  título arriba, dominio abajo y cerrar en la esquina, como el
  navegador que ya conoces. La pestaña abierta va marcada en
  dorado; en modo privado no se muestra título ni imagen.
- **Registro simple**: resumen bonito a la vista y el detalle
  técnico sitio por sitio oculto, solo si tocas **Ver detalle**
  (ahí sigue tocar un sitio para bloquearlo o permitirlo, con
  Deshacer). Íconos propios negro/dorado, sin símbolos tipo emoji.
- **Flotante y segundo plano corregidos**: todo se prepara en
  cuanto el video suena, para que al salir de la app flote y con
  la pantalla apagada siga sonando. Si tu teléfono tiene apagada
  la pantalla flotante para NavShield Pro, la app te lleva al
  ajuste con un botón.
- **Historial con buscador**: busca por título o sitio y borra una
  página o todo el historial. Favoritos también se quitan uno por uno.
- **Incógnito reforzado**: claro en el menú, sin historial, Registro
  ni rastro en NavShield Pro; limpia cookies/datos al entrar y salir.
  Descargas y capturas que guardes sí quedan en tu teléfono.
- **Que tu proveedor no vea los sitios**: DNS cifrado encendido por
  defecto. Tu proveedor no ve los sitios que visitas en las consultas
  DNS; el servidor DNS elegido sí las recibe cifradas para responder.
  Si falla, usa DNS normal solo para no dejarte sin internet.
- **Captura de página completa**: guarda la página entera en tu
  galería y compártela desde el aviso. Páginas gigantes se recortan
  por tamaño seguro.
- **Contraseñas en tu teléfono**: solo si tú quieres, cifradas sin
  nube y con tu huella, PIN o patrón. No se autocompletan solas en
  esta versión; tú copias y pegas. Sin recuperación si borras la app.
- **Modo noche programado**: oscurece páginas solo en tu horario.
- **Aviso de página falsa**: antes de meter contraseña, avisa si el
  sitio parece falso (sin candado, IP, nombre parecido a banco/red).
  Ayuda a revisar; no garantiza que un sitio sea seguro.
- **Interfaz pulida nivel tienda**: Inicio, Navegador, Registro,
  Ajustes, Complementos, historial, Incógnito, bóveda y pestañas
  limpios y ordenados en negro/dorado, tarjetas, íconos propios sin
  emojis, letra que se achica sola para no partir ni cortar palabras
  y secciones desplegables cerradas. Captura completa y Contraseñas
  también están en Complementos.
- **Seguridad reforzada tras ataques**: DNS valida respuestas y
  destinos (CNAME a rastreadores y rebinding a red local fuera),
  nombres locales no salen al DNS público, listas no pueden tumbar
  sufijos como `github.io`/`com.mx`, actualización solo acepta el
  APK exacto de Edgar con la misma firma, descargas piden
  confirmación (más aviso si puede instalar/ejecutar), permisos web
  se niegan por origen, WebRTC/portapapeles de páginas frenados y
  Registro con botón **Borrar Registro** y máximo 24 horas.
- **Privacidad y créditos claros**: sin rastreo propio; qué guarda y
  qué sale a internet está en `PRIVACY.md`, y créditos/licencias de
  listas en `NOTICE.md`.
- Misma app, mismo paquete y llave: instala encima y conserva
  contador y ajustes. Proyecto de Edgar Giovani Escamilla (@_egxgio).

## v4.2.1 (2026-12-26) — logos, íconos propios y textos sin partirse

- **Sitios top con logo**: YouTube, Facebook, Instagram, Wikipedia,
  TikTok, Amazon, Temu y Spotify muestran su logo (dibujado por
  código) en vez de la letra.
- **Anclados con el logo de la página**: tus favoritos aparecen en
  la página de inicio del navegador con el logo real de cada sitio
  (y en la lista de Favoritos); si un sitio no da logo, queda la
  letra de respaldo. En modo privado no se muestran.
- **Íconos propios en toda la app**: nada de emojis; íconos
  vectoriales negro/dorado dibujados por código (trofeo, reloj,
  pausa, escudo, barra inferior, menú, complementos y Ajustes) y
  tipografía cuidada, también en Registro.
- **Textos sin partirse**: Navegador y Seguridad ya no se parten en
  dos líneas, el botón APAGAR se ve completo y ningún botón parte
  palabras; la letra se achica sola si hace falta.
- Misma app, mismo paquete y llave: instala encima y conserva
  contador y ajustes. Proyecto de Edgar Giovani Escamilla (@_egxgio).

## v4.2 (2026-12-26) — nuevo nombre e interfaz de tienda

Se cambió el nombre y el logo por recomendaciones: la app ahora se
llama **NavShield Pro**, con logotipo nuevo de escudo dorado con AD tachado
y el corte de bloqueo, para que se entienda que bloquea anuncios.
Es la misma app: se instala
encima de la versión anterior y conserva tu contador y tus ajustes.

- **Interfaz nueva en toda la app**: Inicio, Registro, Navegador y
  Ajustes con tarjetas grandes, esquinas suaves y barra inferior en
  píldora, en negro/dorado, lista para publicar.
- **Logotipo nuevo**: escudo dorado con AD tachado en negro/dorado,
  también en el ícono de la app.
- **Página de inicio del navegador**: buscador grande redondeado
  (busca con el buscador que elegiste o abre el sitio que escribas),
  tarjeta **Sitios top** (YouTube, Facebook, Instagram, Wikipedia,
  TikTok, Amazon, Temu y Spotify) y tarjeta **Estadísticas de
  protección** con tus cifras reales: bloqueados en total, hoy,
  datos y tiempo ahorrados (estimado) y bloqueados en la sesión.
- Se mantiene todo lo corregido en v4.1: privado sin rastro, no se
  apaga sola con señal débil, Draftea sin anuncios de terceros,
  casinos bloqueados y fail-open para nunca dejarte sin internet.
- Proyecto de Edgar Giovani Escamilla (@_egxgio).

## v4.1 (2026-12-26) — errores reportados en auditoría, corregidos

Se hizo una auditoría completa de la v4.0 y se reportaron errores.
Esta versión los corrige:

- **Privado de verdad**: el modo privado ya no deja rastro en el
  Registro, las estadísticas ni el ahorro, y limpia cookies y
  datos al salir (también si el teléfono cierra la app en privado).
- **Ya no enciende solo tras reiniciar** si lo habías pausado o
  apagado.
- **"Esperando red" claro**: con señal débil la app lo dice así,
  no se ve apagada, y vuelve sola sin perder el reintento.
- **Más anuncios caen**: los subdominios de anuncios y rastreo de
  sitios grandes ya no se salvan por el candado de raíces
  protegidas; Draftea sigue abriendo sin sus anuncios de terceros
  y los bancos y redes siguen protegidos.
- **Navegador más seguro**: popups automáticos ya no roban la
  pantalla, hay límite de pestañas, las páginas de phishing o
  malware se bloquean también al abrirlas directo, y un casino
  bloqueado ya no se salta con Traducir.
- **Bloquear desde el Registro funciona siempre**, aunque el sitio
  padre estuviera permitido.
- **Listas que no encogen**: una actualización mala o parcial ya no
  deja la lista más débil, y el bloqueo completo no se queda en
  ligero diciendo que está encendido.
- **Contador y Registro no pierden datos** si el teléfono cierra la
  app de golpe; el widget se actualiza y no muestra la cifra de ayer.
- **Actualización verificada**: una descarga incompleta ya no llega
  al instalador; la app avisa y ofrece reintentar. También avisa de
  versión nueva con la app abierta.
- **Pausa y apagado mandan también en el navegador**, los avisos
  de cookies se pueden volver a esconder en la misma página, las
  pestañas normales sobreviven si el teléfono cierra la app, y los
  errores de red o certificado se explican en español en vez de
  dejar la página en blanco.
- Se mantiene todo lo anterior: casinos bloqueados, cifras
  completas sin cortarse y fail-open para nunca dejarte sin
  internet.
- Gracias a los reportes seguimos actualizando. Proyecto de
  Edgar Giovani Escamilla (@_egxgio).

## v4.0 (2026-12-25) — pestañas, cookies, ahorro y pausa en notificación

- **Interfaz nueva combinada**: limpia y profesional, tarjetas
  suaves con más aire, tipografía clara, iconos consistentes,
  barra inferior con píldora dorada en la sección activa y
  navegador con barra redondeada tipo navegador real. Negro y
  dorado NavBLOK, con su logo, fácil para quien la usa por
  primera vez.
- **1. Avisos de cookies fuera**: en el navegador, los banners
  de consentimiento se esconden solos (interruptor en
  Complementos, encendido). Solo se esconden: NavBLOK no acepta
  nada por ti ni toca el resto de la página.
- **4. Toca un sitio en el Registro**: cualquier dominio de
  "Lo que más se bloquea" o de la actividad reciente se puede
  bloquear o permitir al instante, con confirmación clara y
  botón Deshacer. Las raíces protegidas (bancos, redes, Draftea)
  no se pueden bloquear para no romper tus apps. Lo bloqueado
  por ti también se ve y se quita en Ajustes → Lista blanca.
- **6. Datos y tiempo ahorrados**: Registro e Inicio muestran
  cuánto te has ahorrado, marcado como estimado (cada bloqueo
  cuenta como unos 30 KB y un cuarto de segundo no descargado).
- **7. Pestañas de verdad**: abre, cambia y cierra pestañas con
  su lista en tarjetas; los enlaces que abren ventana nueva van
  a una pestaña nueva. Pantalla completa en videos y subir
  archivos ya funcionan (antes esos botones no hacían nada).
- **10. Pausa desde la notificación**: la notificación
  permanente trae botón **Pausar 5 min** y, en pausa,
  **Reanudar**, con los minutos que faltan.
- Se mantiene todo lo anterior: ya no se apaga solo con señal
  débil y vuelve solo, Draftea abre sin sus anuncios de
  terceros, casinos bloqueados, cifras completas sin cortarse
  y fail-open para nunca dejarte sin internet.
- Gracias a los reportes seguimos actualizando. Proyecto de
  Edgar Giovani Escamilla (@_egxgio).

## v3.9 (2026-12-25) — interfaz nueva limpia, cifras completas

- **Cifras que ya no se cortan**: en Registro, Semana y Total se
  veían como "15,7…" porque el tamaño automático no encogía la
  cifra y la cortaba con puntos. Ahora el tamaño se elige según la
  longitud del número y nunca se usa corte con puntos: 15,764,
  100,000 y cifras mayores se ven completas en Registro, en el
  contador de Inicio, en el escudo del navegador y en el widget.
- **Interfaz rediseñada completa**: superficies oscuras planas y
  limpias, tarjetas sin degradados, dorado solo como acento,
  encabezado alineado a la izquierda, pestañas discretas con el
  dorado en la activa y botones secundarios claros. Inicio,
  Registro, Navegador y Ajustes se ven como una app profesional.
- **Estadísticas claras**: panel principal con escudo y la cifra
  grande de "anuncios y rastreadores bloqueados" hoy y en total;
  Registro con Hoy/Semana/Total en columnas limpias, cifra blanca
  completa y etiqueta chica; página de inicio del navegador con
  su escudo y conteo grande.
- **Widget nuevo**: escudo, cifra grande de hoy completa, etiqueta
  y estado, en la misma línea visual de la app.
- Se mantiene todo lo de v3.8: Draftea abre sin sus anuncios de
  terceros, casinos bloqueados, ya no se apaga solo con señal
  débil y vuelve solo, pausa también en el navegador.
- Gracias a los reportes seguimos actualizando.

## v3.8 (2026-12-25) — anuncios de Draftea fuera, Draftea abre

- **Sin anuncios en Draftea**: a pedido de Edgar, sus subdominios
  de anuncios y rastreo (ads., tracking., analytics. y similares
  en draftea.mx, draftea.com y draftea.me) se bloquean, y los
  dominios de anuncios de terceros que usan las apps (AppLovin,
  DoubleClick, Unity Ads, medición y rastreo) van también en la
  lista propia para caer desde la instalación y en modo ligero.
- **Draftea sigue abriendo**: su núcleo no se bloquea ni entra a
  la lista de casinos. Límite honesto: anuncios propios servidos
  desde el dominio principal de Draftea no se pueden quitar por
  DNS sin tumbar la app; esos solo se van si Draftea los sirve
  desde un dominio de anuncios.
- Casinos y apuestas en general siguen bloqueados igual.
- Gracias a los reportes seguimos actualizando.

## v3.7 (2026-12-25) — ya no se apaga solo, Registro arreglado

- **Ya no se apaga en automático**: con señal débil, unas cuantas
  consultas fallidas ya no apagan el bloqueador. Ahora cuenta el
  tiempo seguido sin respuesta (reconstruye a los 30 s) y, si la red
  sigue caída a los 60 s, suelta el túnel para no dejarte sin
  internet pero sigue esperando y **vuelve solo** cuando la red
  responde, sin que tengas que encenderlo a mano.
- **Registro arreglado**: el número ya no se parte en dos renglones
  (15,764 se ve completo), la actividad reciente se guarda en el
  teléfono y ya no amanece vacía, y "Lo que más se bloquea (en
  total)" va en filas alineadas con el conteo dorado a la derecha.
- **Draftea con candado**: draftea.mx, draftea.com y draftea.me
  nunca se bloquean, aunque la lista de casinos descargada los
  trajera. El candado ahora cubre también la lista principal para
  bancos, redes, gobierno y servicios (incluye googlevideo.com,
  cdninstagram.com, google.com.mx, bbva.com y banorte.com.mx).
- **Bloqueo completo apagado = lista ligera al instante** (antes
  apagarlo no hacía nada) y una actualización parcial con mala red
  ya no encoge la lista buena.
- **Navegador**: Traducir y Lector limpio ya se ven (el diálogo se
  cierra antes), la pausa de 5 minutos también pausa el navegador,
  sus bloqueos cuentan en Hoy/Registro, girar el teléfono ya no
  pierde la página ni el modo privado, los anuncios rapidísimos
  solo aceleran el video con anuncio y un casino conocido también
  se bloquea como página principal.
- **Widget y contador honestos**: el widget se refresca al apagar
  y al abrir la app, su número no se parte, y el contador ya no
  retrocede si el teléfono mata la app.
- Gracias a los reportes seguimos actualizando.

## v3.6 (2026-12-23) — bloqueo todavía más potente

- Bloqueo completo: HaGeZi Ultimate en vez de Pro, en unión con
  OISD big, AdGuard DNS filter, StevenBlack, lista propia y
  aprendidos locales.
- Casinos y apuestas: se suma HaGeZi Gambling medium (~115,712
  dominios; Ultimate no la incluía) en cada actualización y una
  semilla embebida de casinos conocidos. Unión total medida:
  645,852 dominios podados. Draftea no se bloquea.
- Raíces protegidas, lista que nunca se encoge y fail-open absoluto
  intactos. Navegador con reglas cosméticas seguras ampliadas.
- Gracias a los reportes seguimos actualizando.

## v3.5 (2026-12-23) — anuncios rapidísimos en el navegador

- Complemento nuevo **⚡ Anuncios rapidísimos** (encendido por
  defecto): en videos web detecta el anuncio, lo silencia, lo acelera
  a 8x y pulsa Saltar cuando se puede; al terminar restaura
  velocidad, volumen y silencio. El video normal no se toca.
- Solo en el navegador de NavBLOK, no en apps oficiales.
- Gracias a los reportes seguimos actualizando.

## v3.4 (2026-12-23) — bloqueo completo, lista propia y aprendizaje

- Configuración ganadora guardada en `docs/BLOQUEO-CONFIG.md`
  (93% verificado en el teléfono; techo DNS ~97%, no 100%).
- **Bloqueo completo** (encendido): descarga en el teléfono las
  listas públicas más grandes (OISD big, HaGeZi Pro, AdGuard DNS
  filter y StevenBlack) y las combina con la lista propia
  `navblok-blocklist.txt`: ~470,000 dominios, deduplicados y podados.
  Bancos, redes, gobierno y servicios conocidos nunca se bloquean.
  Apagado = lista ligera de siempre.
- **Lista propia NavBLOK** (`navblok-blocklist.txt`, MIT): dominios
  descubiertos y verificados por el proyecto; crece con reportes
  confirmados, sin subir datos de usuarios. Las listas públicas se
  descargan de su proyecto; no se copian en el repo.
- **Aprendizaje local**: descubre subdominios con pinta de anuncio
  que se repiten. Solo bloquea solo lo obvio (5+ veces); lo demás
  aparece en Ajustes → Descubiertos para Bloquear/Permitir de un
  toque. Todo queda en el teléfono y se puede borrar.
- Se quitó la pestaña de descarga de videos: no servía para enlaces
  de redes sociales y no se promete lo que no se puede. Quedan
  Inicio, Navegador, Registro y Ajustes; el navegador sigue
  descargando archivos web normales.
- Gracias a los reportes seguimos actualizando.


## v3.3 (2026-12-23) — actualización de un toque

- Reporte: la app avisaba que había actualización pero no se veía cómo
  descargarla. Causa: el botón solo estaba en Inicio bajo el contador
  y en Ajustes solo salía un aviso; además la versión interna quedó
  en 3.1 y el aviso nunca se apagaba.
- Ahora el botón Descargar e instalar aparece en Inicio y en Ajustes,
  con progreso, reintento, enlace a la página de descarga y
  continuación automática tras dar el permiso de instalar. La versión
  comparada es la real instalada.
- Verificado en bucle: 150 tests x 1000 = 150,000 pass / 0 fail.

## v3.2 (2026-12-23) — anti-salto por IP y diagnóstico

- Regresión reportada: la prueba bajó de 97% a 15% en un navegador.
  Anti-salto v2 por IPs DoH conocidas (solo 443), lista activa en
  unión con la embebida para que una actualizada chica no la reemplace,
  y diagnóstico visible en Ajustes.
- Verificado en bucle: 144 tests x 1000 = 144,000 pass / 0 fail.

## v3.1 (2026-12-23) — navegador renovado y anti-salto de navegadores

- Interfaz del navegador rediseñada tras el reporte de Edgar ("no
  parece interfaz de navegador"): barra de dirección redondeada con
  candado y micrófono, escudo con contador de bloqueados, pestañas
  (1), menú ⋮ con complementos/privado/favoritos/historial/borrar y
  barra inferior compacta. Página a pantalla casi completa.
- Anti-salto DoH: Un navegador con DNS seguro se brincaba el filtro y la
  prueba salía 6%. Se bloquean solo nombres de endpoints DoH
  conocidos, con interruptor y respeto a la lista blanca del usuario;
  servicios raíz intactos y fail-open sin quitar internet.
- Regresión completa probada. Tests de lógica en JVM: 141.

## v3.0 (2026-12-23) — actualización, seguridad y DNS cifrado

- Actualización desde la app con GitHub Releases (avisa, descarga e
  instala con permiso; nunca sola ni en silencio).
- Anti-phishing y anti-minería con interruptor en Ajustes, semilla
  embebida y actualización en línea (Phishing Army + NoCoin).
  Bancos y redes protegidos contra falsos positivos.
- DNS cifrado DoH opcional, apagado por defecto, con respaldo a DNS
  normal si falla.
- Favoritos e historial del navegador; modo privado no guarda nada.
- Interfaz renovada nivel tienda de apps: navegación con íconos,
  tarjetas grandes negro/dorado y accesos rápidos.
- Firewall total por app queda como siguiente fase, sin fingirlo.
- Regresión completa de los errores recientes probada en JVM.

## v2.7 (2026-12-23) — complementos propios del navegador

- Nueva sección **Complementos de NavBLOK** en la pestaña Navegador,
  gratis, sin tienda ni extensiones de otros navegadores: scripts propios fijos
  de la app, sin código remoto arbitrario.
- **Modo oscuro en páginas**: interruptor que oscurece páginas
  blancas con filtro CSS (imágenes y video se re-invierten para verse
  normales); reversible al apagarlo.
- **Quitar huecos de anuncios**: esconde contenedores de anuncios
  conocidos con selectores seguros, sin comodines amplios que puedan
  esconder contenido bueno.
- **Velocidad de video**: botones 1x, 1.5x y 2x para los videos
  HTML5 de la página abierta.
- **Traducir esta página**: abre la página en el traductor web
  público de Google para leerla en español. Límite honesto: la
  dirección se manda a ese traductor y páginas con sesión protegida
  pueden no traducirse.
- **Lector limpio**: extrae el texto principal del artículo y lo
  muestra grande y legible en negro/dorado, sin scripts externos;
  el texto de la página va escapado.
- Los interruptores se guardan y se aplican al cargar cada página.
  Errores de script no tumban la app (try/catch en todo).
- Tests de lógica en JVM: 100 pruebas.

## v2.6.1 (2026-12-23) — nuevo nombre: NavBLOK

- La app se renombró a **NavBLOK** (sin EGX en el nombre): navegador
  sin anuncios, gratis, además de bloqueador
  de anuncios para todo el teléfono.
- Nombre nuevo en el lanzador, título, bienvenida, notificación, sesión
  VPN, widget, Acerca de.
- Logo nuevo: mismo escudo dorado sobre negro, ahora con la letra N,
  en icono adaptativo, monocromo y notificación.
- El paquete (`com.egxgio.sinanuncios`) y la llave de firma no
  cambiaron: se instala encima de BLOK by EGX conservando contador,
  ajustes, lista blanca y apps excluidas. El crédito del creador,
  Edgar Giovani Escamilla, y su Instagram @_egxgio se mantienen.
- Navegador con **modo privado**: botón en la pestaña Navegador; al
  entrar y al salir se borran cookies, historial, caché y formularios,
  y mientras está encendido no se guarda nada (sin caché en disco ni
  almacenamiento web). Botón **Borrar datos del navegador** en el
  navegador y en Ajustes, con confirmación.
- **Buscador a elegir** en Ajustes → Navegador: DuckDuckGo, Google o
  Bing. Anti-rastreo ya incluido: la lista de bloqueo frena
  rastreadores dentro de las páginas y las cookies de terceros están
  apagadas.
- Honesto: no es VPN de otro país (la VPN local solo filtra DNS, tu IP
  no cambia), no acepta extensiones de otros navegadores y no trae IA.
- Tests de lógica en JVM: 82 pruebas.

## v2.6 (2026-12-23) — interfaz nueva, navegador y descargas, todo gratis

- Interfaz más bonita y amigable: encabezado con logo, estado en
  píldora con color (verde bloqueando, ámbar en pausa, gris apagado),
  botón principal con gradiente dorado, anillo y respuesta al tocar,
  contador en tarjeta, avisos amables, pestañas con íconos, tarjetas
  redondeadas con sombra, estadísticas en cajitas y ajustes con íconos.
  Misma lógica de red de la v2.5.1, sin tocarla.
- Nuevo navegador integrado 100% gratuito, sin pagos ni anuncios
  propios: dirección/búsqueda, atrás/adelante/recargar, barra de
  progreso y bloqueo de anuncios/rastreadores dentro de las páginas con
  la misma lista, con contador propio. Descargas pasan al gestor del
  teléfono y los enlaces externos se abren en su app.
- Nueva sección Descargar: pega el enlace directo de un video público
  mp4/webm o compártelo desde otra app eligiendo BLOK en el menú
  Compartir; se guarda automático en Descargas con nombre limpio.
  Límite honesto: nada de sesión, historias privadas, DRM ni saltar
  protecciones; si el enlace de Instagram/TikTok/Facebook/X no deja
  descargar directo, la app lo avisa en simple.
- Tests de lógica en JVM: 72 pruebas.

## v2.5.1 (2026-12-23) — aviso falso de DNS privado y título cortado

- Corregido el aviso "El DNS privado está activo, ponlo en Automático"
  que salía aunque ya estuviera en Automático: en ese modo Android puede
  marcar el DNS privado como activo (DoT oportunista), pero las consultas
  siguen pasando por el filtro de BLOK. Ahora el aviso solo sale si hay
  un servidor especificado en DNS privado, que sí se salta el bloqueo.
- El título "BLOK by EGX" ya no se corta arriba: la app respeta la barra
  de estado y la de navegación en pantallas altas.
- Tests de lógica en JVM: 47 pruebas.

## v2.5 (2026-12-23) — que nunca te deje sin internet

- Al cambiar de red (WiFi a datos o al revés) el túnel se reconstruye solo;
  antes podía quedar apuntando a la red anterior y el DNS moría, lo que se
  sentía como quedarse sin señal.
- Si ningún servidor DNS responde, BLOK contesta error rápido (SERVFAIL)
  y prueba servidores de respaldo, en vez de dejar las apps esperando.
- Vigilancia del túnel: si muere en silencio se reinicia, y si no puede,
  BLOK se apaga limpio y avisa, para que el teléfono siga con su internet.
- El estado encendido/pausado/apagado se guarda: si el teléfono mata el
  proceso, al volver se respeta lo último que pidió el usuario.
- Aviso en la app y en la notificación si Android tiene activo
  "Bloquear conexiones sin VPN", porque eso corta el internet al apagar
  BLOK. Nueva tarjeta en Ajustes: "Si se va el internet".
- Tests de lógica en JVM en `tests/LogicTest.java` (39 pruebas en esa versión).

## v2.4

- Botón de reinicio de contador en Ajustes, con confirmación.

## v2.3

- Bienvenida de primera instalación con la historia del proyecto,
  agradecimiento, Instagram @_egxgio y lenguaje de programación.

## v2.2

- Nuevo nombre **BLOK by EGX** y logo (escudo dorado con B).

## v2.1

- Fácil de usar: Inicio ultra simple, bienvenida de una pantalla,
  ajustes con explicación de una línea.

## v2.0

- Listas actualizables, pausa 5 minutos, registro en vivo, estadísticas,
  lista blanca, apps excluidas, DNS a elegir, encendido al reiniciar,
  widget.

## v1.3

- Lista de bloqueo embebida de 114,937 dominios. Prueba de bloqueo
  en el teléfono: 97% (126 de 130), techo del filtrado por DNS.

## v1.0

- Primera versión: VPN local que filtra solo DNS, bloquea dominios
  de anuncios y rastreadores, botón grande y contador. Nació porque
  Edgar quería bloquear los anuncios de su teléfono con su propia
  app. Historial completo en `HISTORIAL.md`.
