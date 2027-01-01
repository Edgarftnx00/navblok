# Privacidad de NavShield Pro

NavShield Pro es una app de Edgar Giovani Escamilla (@_egxgio). No tiene
cuentas, no tiene anuncios propios, no vende datos y no incluye rastreo
propio ni analítica de terceros.

## Qué trabaja en tu teléfono

- El bloqueo usa una VPN local solo para consultas DNS. No es una VPN de
  otro país: no cambia tu IP ni tu país y el tráfico normal no pasa por
  un servidor de NavShield Pro.
- En tu teléfono se guardan ajustes, contador, Registro (máximo
  24 horas, con botón **Borrar Registro**), historial, favoritos,
  pestañas normales, listas descargadas y aprendizaje local. Todo
  en almacenamiento privado de la app y sin respaldo en la nube
  (`allowBackup=false`).
- En Incógnito no se guarda historial, Registro, contador, favoritos,
  pestañas, miniaturas ni aprendizaje en NavShield Pro. Al entrar y salir
  se limpian cookies y datos web; algún sitio puede pedir iniciar sesión
  otra vez. Descargas y capturas que tú guardes sí quedan en tu teléfono.

## Qué sale a internet

- Las consultas DNS permitidas van al servidor DNS que elijas
  (Cloudflare, Google o Quad9). Con DNS cifrado encendido, tu proveedor de
  internet no ve los nombres de los sitios en esas consultas; el servidor
  DNS elegido sí las recibe cifradas para responder. Si el cifrado o el
  servidor elegido falla, se prueba DNS normal y servidores de respaldo
  conocidos para no dejarte sin internet; durante ese respaldo tu
  proveedor sí podría ver nombres y otro servidor DNS recibe la consulta.
  Nombres de red local (`.local`, `.lan`, etc.) no se mandan al DNS
  público.
- Las páginas que abres, búsquedas, descargas y logos de sitios guardados
  se piden a esos sitios, como en cualquier navegador.
- Las listas de bloqueo se actualizan solas cada semana solo con
  WiFi (red no medida); a mano puedes actualizar cuando quieras.
  La app revisa actualización en GitHub al abrir, como máximo una
  vez por hora.
  Esas descargas revelan tu IP y la versión de NavShield Pro a esas
  fuentes, como cualquier descarga. No llevan cuenta ni identificador
  de tu teléfono.
- Traducir manda la dirección de la página al traductor web público solo
  cuando tocas Traducir y confirmas; se quitan parámetros con pinta de
  token. La voz la escucha el reconocedor de tu teléfono solo cuando
  tocas el micrófono y confirmas. En Incógnito avisa antes igual.
- La protección anti-phishing/anti-minería sigue activa aunque pauses
  o apagues el bloqueador de anuncios.

## Contraseñas

El gestor de contraseñas es opcional y local: se guarda cifrado con
AES-GCM y una llave en Android Keystore, sin nube. Para abrir la bóveda
pide huella, PIN o patrón del teléfono; se bloquea al cerrar, al salir
de la app o en 2 minutos, y una contraseña mostrada se oculta sola en
15 segundos. No se autocompleta solo en esta versión. Si borras la app,
pierdes el teléfono o borras la bóveda, no hay recuperación.

## Límites honestos

Ningún bloqueador promete 100% siempre. Anuncios servidos desde el mismo
dominio que el contenido, dentro de apps oficiales o dentro del propio
video pueden no separarse sin romper el servicio. El aviso de página falsa
ayuda a revisar antes de meter una contraseña, pero no garantiza que un
sitio sea seguro.
