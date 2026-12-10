<div align="center">

<h1>CitaVex</h1>

<p><strong>Tu agenda, tus clientes y tu equipo en una sola aplicación de escritorio.</strong></p>

<p>Organiza el día por profesional o puesto, encuentra huecos para cada servicio y consulta el historial de cada cliente.</p>

<p>
  <a href="https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/CitaVex-1.0.0.msi"><img alt="Descargar para Windows x64, MSI" src="https://img.shields.io/badge/Windows_x64-Descargar_MSI-3730A3?style=for-the-badge"></a>
  <a href="https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/citavex_1.0.0_amd64.deb"><img alt="Descargar para Linux x64, DEB" src="https://img.shields.io/badge/Linux_x64-Descargar_DEB-0F766E?style=for-the-badge"></a>
</p>

<p><a href="https://github.com/xilefvm/JAVA/releases/tag/citavex-v1.0.0">Versión 1.0.0 y sumas SHA-256</a> · Java incluido · SQLite local</p>

<p><a href="#instalar-citavex">Instalación</a> · <a href="#primer-uso">Primer uso</a> · <a href="#guía-de-la-agenda">Agenda</a> · <a href="#datos-y-copias-de-seguridad">Copias y recuperación</a> · <a href="#desarrollo">Desarrollo</a></p>

</div>

<p align="center">
  <img src="docs/imagenes/agenda.png" width="1000" alt="Agenda diaria de CitaVex con una cita de ejemplo y columnas por profesional o puesto">
  <br>
  <em>Agenda diaria de un negocio de ejemplo. Cada columna corresponde a un profesional o puesto.</em>
</p>

## Un vistazo a CitaVex

- **Agenda.** Planifica por profesional, box o sillón. CitaVex propone horas libres según la duración del servicio y comprueba los solapes al guardar.
- **Clientes.** Guarda los datos de contacto y consulta el historial de citas. Personaliza el campo adicional según tu actividad, como **Matrícula** para un taller.
- **Catálogo.** Define qué servicios ofreces, cuánto duran, quién los realiza y qué puestos están disponibles.
- **Datos.** Trabaja con una base local en un solo equipo. Crea una copia cifrada desde Ajustes y recupérala desde la misma pantalla.

<table>
  <tr>
    <td width="50%"><img src="docs/imagenes/clientes.png" alt="Listado, ficha e historial de un cliente de ejemplo"></td>
    <td width="50%"><img src="docs/imagenes/catalogo.png" alt="Catálogo con servicios de ejemplo, duración, precio y disponibilidad"></td>
  </tr>
  <tr>
    <td><strong>Clientes</strong><br>Ficha e historial junto al buscador.</td>
    <td><strong>Catálogo</strong><br>Servicios, profesionales y puestos.</td>
  </tr>
</table>

## Instalar CitaVex

Cada instalador incluye el entorno Java que necesita CitaVex. Puedes usarlo en un equipo con Windows o Linux x64 aunque nunca hayas instalado Java.

| Sistema | Instalador | Cómo abrirlo |
| --- | --- | --- |
| Windows x64 | [`CitaVex-1.0.0.msi`](https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/CitaVex-1.0.0.msi) | Sigue el asistente y abre **CitaVex** desde Inicio. La instalación es por usuario. |
| Linux x64 | [`citavex_1.0.0_amd64.deb`](https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/citavex_1.0.0_amd64.deb) | Usa el instalador de paquetes de tu sistema o ejecuta `sudo apt install ./citavex_1.0.0_amd64.deb` desde la carpeta de descarga. Paquete verificado en Ubuntu 24.04. |

Si ya usabas CitaVex con la misma cuenta del sistema, seguirá abriendo los datos de la carpeta `.citavex` de tu perfil. Si lo abres por primera vez, completa el asistente de bienvenida.

## Arranque rápido

Necesitas **JDK 27**, **Apache Maven** y una sesión de escritorio para abrir JavaFX. Maven descarga las dependencias la primera vez que las necesita. Tras clonar la colección, entra en `JAVA/CitaVex` para ejecutar los comandos.

```bash
git clone https://github.com/xilefvm/JAVA.git
cd JAVA/CitaVex
```

```powershell
java -version
mvn -version
mvn javafx:run
```

Comprueba que `mvn -version` también indique Java 27. Si Maven usa otro JDK, ajusta `JAVA_HOME` para que apunte al directorio del JDK 27 y vuelve a comprobarlo. Si PowerShell no encuentra `mvn`, añade la carpeta `bin` de Maven al `PATH` o invoca `mvn.cmd` por su ruta completa. La ventana principal tiene un tamaño fijo de 1200 × 680.

## Primer uso

<details>
<summary>Ver el asistente de bienvenida</summary>

![Asistente de bienvenida con opciones de negocio, días de apertura y horario](docs/imagenes/bienvenida.png)

</details>

1. **Elige el tipo de negocio.** El asistente ofrece **Peluquería o estética**, **Clínica o consulta**, **Taller o servicios técnicos** y **Otro negocio**. El perfil propone un nombre para el campo adicional de la ficha del cliente, como **Matrícula** en un taller.
2. **Indica cuándo abres.** Marca los días de atención y escribe las horas en formato de 24 horas, por ejemplo, `09:00` y `18:00`. Los días cerrados quedan fuera de la búsqueda de huecos.
3. **Decide si quieres ejemplos.** Puedes empezar con servicios y profesionales de muestra o preparar tu propio catálogo. Pulsa **Empezar** para guardar la configuración.

El asistente se muestra una vez por base de datos. Al pulsar **Empezar** o cerrar el diálogo, CitaVex guarda el perfil seleccionado y la marca de bienvenida completada. Al volver a abrir la aplicación con el mismo archivo SQLite, entrarás directamente en la aplicación. Puedes ajustar el perfil, el horario y la etiqueta del campo adicional desde **Ajustes**.

### Prepara tu primera reserva

- En **Catálogo → Servicios**, crea o revisa los servicios que aparecerán al agendar. Define su duración en minutos y, si corresponde, su precio y categoría.
- En **Catálogo → Profesionales y puestos**, da de alta a quien atiende o el lugar donde se realiza el servicio, como un box, un sillón o un puesto de taller. Marca el recurso como disponible para poder seleccionarlo.
- En **Clientes**, pulsa **Nuevo cliente** y guarda al menos el nombre. Puedes añadir teléfono, correo, notas y el dato específico de tu actividad. La búsqueda admite nombre o teléfono y la ficha muestra el historial de citas.

## Guía de la agenda

### Reservar un hueco

<details>
<summary>Ver el formulario de nueva cita</summary>

![Formulario de nueva cita con selección de cliente, servicio, profesional y hora](docs/imagenes/nueva-cita.png)

</details>

1. Abre **Agenda**, navega al día que te interesa y pulsa **Nueva cita**.
2. Selecciona el cliente, el servicio y el profesional o puesto. Revisa la fecha y elige una hora libre en **Mañana** o **Tarde**.
3. Añade notas si necesitas recordar el motivo de la visita o alguna preferencia y confirma la reserva.

CitaVex calcula la hora de fin a partir de la duración del servicio. El selector sugiere inicios en pasos de 15 minutos dentro del horario de apertura. Por ejemplo, para un servicio de 45 minutos con cierre a las 18:00, el último inicio sugerido es a las 17:15 si el recurso está libre. Al guardar se vuelve a comprobar que el recurso no tenga otra cita solapada.

La vista diaria permite buscar por cliente y filtrar por estado o profesional. Usa **Hoy** para regresar a la fecha actual.

### Mover, confirmar o cerrar una cita

```mermaid
flowchart LR
    P[Programada] --> C[Confirmada]
    P --> F[Completada]
    C --> F
    P --> X[Cancelada]
    C --> X
    P --> A[No asistió]
    C --> A
```

- **Reprogramar.** Haz doble clic sobre el bloque de la cita o selecciónalo y pulsa **Reprogramar**. Elige el nuevo hueco y guarda.
- **Confirmar.** Selecciona una cita programada y pulsa **Confirmar** cuando el cliente haya confirmado su asistencia.
- **Completar.** Registra que el servicio se realizó pulsando **Completar**.
- **Cancelar o registrar una ausencia.** Usa **Cancelar cita** o **No asistió** según corresponda. Ambos estados liberan la franja del recurso y dejan constancia en el historial.

### Atajos de teclado

| Tecla | Acción |
| --- | --- |
| `Ctrl + N` | Abrir el diálogo de nueva cita |
| `Ctrl + 1` / `Ctrl + 2` / `Ctrl + 3` / `Ctrl + 4` | Ir a Agenda, Clientes, Catálogo o Ajustes, respectivamente |
| `↑` / `↓` / `←` / `→` | Recorrer las citas visibles por hora con el foco en la línea de tiempo |
| `Inicio` / `Fin` | Seleccionar la primera o la última cita visible |
| `Intro` / `Espacio` | Abrir la reprogramación de la cita seleccionada |

## Datos y copias de seguridad

![Ajustes de CitaVex con el horario de apertura y las opciones de copia cifrada](docs/imagenes/ajustes.png)

| Sistema | Ruta predeterminada |
| --- | --- |
| Windows | `%USERPROFILE%\.citavex\citavex.db` |
| Linux | `~/.citavex/citavex.db` |

Cada perfil del sistema tiene su propia base. El archivo reúne las citas, clientes, catálogo, horario y estado de la bienvenida.

### Guardar una copia cifrada

1. Abre **Ajustes → Datos y ayuda → Crear copia cifrada**.
2. Elige dónde guardar el archivo `.cvx` e introduce una contraseña de al menos 12 caracteres. Guarda la contraseña por separado, ya que la necesitarás para recuperar la copia.
3. Espera al aviso **Copia cifrada guardada**. Puedes seguir utilizando la aplicación una vez termine.

La copia contiene una instantánea coherente de SQLite, incluidos los cambios confirmados que siguen en el registro WAL. CitaVex protege el archivo `.cvx` con AES-256-GCM y deriva la clave de la contraseña mediante PBKDF2-HMAC-SHA-256 con una sal aleatoria. El archivo SQLite de trabajo y la base extraída durante la recuperación son archivos SQLite normales. Para protegerlos en reposo, usa un volumen cifrado.

### Recuperar una copia

1. Abre **Ajustes → Datos y ayuda → Recuperar copia** y selecciona el archivo `.cvx`.
2. Confirma con **Recuperar y cerrar** e introduce la contraseña de la copia.
3. Cuando veas **La copia está lista**, pulsa **Cerrar CitaVex**. La siguiente vez que abras la aplicación se cargarán los datos recuperados.

CitaVex comprueba la contraseña y la integridad de la base antes de programar el cambio. Cada recuperación guarda la base en un archivo nuevo junto a la original. Las bases anteriores siguen en la misma carpeta. Si la recuperación falla, el siguiente inicio seguirá usando la base activa.

Si necesitas volver manualmente a la base original, cierra CitaVex y renombra `citavex.db.activa` a `citavex.db.activa.anterior` en la carpeta de datos. El archivo `.activa` contiene el nombre de la base seleccionada.

Si ejecutas la aplicación desde un IDE, puedes indicar un archivo de pruebas con la opción de JVM `-Dcitavex.db=C:/ruta/citavex-pruebas.db`. Si ese archivo es nuevo, aparecerá el asistente de bienvenida. La aplicación está configurada para trabajar con SQLite local en un solo equipo. Cada equipo que arranque con su propia base tendrá sus propios datos.

## Desarrollo

```mermaid
flowchart LR
    I[JavaFX · FXML · CSS] --> S[Servicios y modelo]
    S --> R[Repositorios JDBC]
    R --> D[(SQLite)]
```

### Estructura del proyecto

- **Interfaz.** El paquete `com.citavex.ui` reúne los controladores y diálogos JavaFX. Las vistas están en [FXML](src/main/resources/fxml) y los estilos en [citavex.css](src/main/resources/css/citavex.css).
- **Reglas de negocio.** Los paquetes `service` y `model` contienen la lógica de disponibilidad, configuración, duración de citas y transiciones de estado.
- **Persistencia.** Los repositorios usan JDBC y HikariCP gestiona las conexiones. El [esquema SQL](src/main/resources/db/schema.sql) define las tablas y añade protecciones contra solapes del mismo recurso.
- **Arranque.** [Launcher](src/main/java/com/citavex/Launcher.java) sirve como punto de entrada. [CitavexApp](src/main/java/com/citavex/CitavexApp.java) abre la base, prepara la ventana e inicia la bienvenida cuando corresponde.

### Cambios en el esquema

SQLite registra la versión del esquema en `PRAGMA user_version`. La primera versión adopta las bases existentes y conserva sus datos. Para evolucionar el esquema, añade un script nuevo al final de la lista de migraciones de [DatabaseConfig](src/main/java/com/citavex/config/DatabaseConfig.java). El arranque aplica las versiones pendientes y registra el avance dentro de la misma transacción.

### Pruebas y compilación

```powershell
mvn test
mvn package
```

`mvn test` ejecuta pruebas de reglas de negocio, persistencia, arquitectura y JavaFX. Los [escenarios Cucumber](src/test/resources/features) describen en español flujos como reservar, reprogramar, registrar clientes y reiniciar tras completar la bienvenida. Ejecuta la suite en una sesión gráfica interactiva para que las pruebas de interfaz puedan abrir y manejar sus ventanas.

`mvn package` ejecuta las pruebas y genera `target/citavex-1.0.0-SNAPSHOT.jar`, el artefacto Maven del proyecto. Para abrir la aplicación desde el código fuente, usa `mvn javafx:run`.

| Resultado generado | Ruta |
| --- | --- |
| Informes de pruebas de Maven Surefire | `target/surefire-reports/` |
| Escenarios Cucumber en HTML | `target/informe-bdd/index.html` |
| Cobertura JaCoCo | `target/site/jacoco/index.html` |
| Capturas de la agenda, formularios y bienvenida | `target/capturas/` |

La suite de la versión **1.0.0** superó **60 pruebas en Windows** y **60 en Ubuntu**. Entre otros casos, cubre los solapes de citas, la persistencia tras reiniciar y la recuperación de copias cifradas.

### Generar los instaladores

Configura `JAVA_HOME` con un JDK 27 de la arquitectura correspondiente y añade Maven al `PATH`. Cada paquete se genera en su propio sistema operativo.

**Windows.** Añade WiX al `PATH` y ejecuta desde la raíz del proyecto:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\empaquetar-windows.ps1
```

El script genera el `.msi` en `target/distribucion/`. Puedes usar `-SoloImagen` para crear una versión portátil sin WiX y `-Maven` para indicar la ruta completa de `mvn.cmd`.

**Linux.** Necesitas las herramientas de Debian, incluido `fakeroot`. Ejecuta desde la raíz del proyecto:

```bash
bash scripts/empaquetar-linux.sh
```

El script genera el `.deb` en `target/distribucion/`. Ambos scripts ejecutan las pruebas por defecto y requieren una sesión gráfica para las pruebas JavaFX. Para compilar sin ejecutarlas, usa `-SinPruebas` en Windows o `--sin-pruebas` en Linux.

La [plantilla de GitHub Actions](https://github.com/xilefvm/JAVA/blob/main/CitaVex/scripts/instaladores-citavex.yml) permite generar ambos instaladores desde la colección al colocarla en `.github/workflows/` en la raíz del repositorio. Los instaladores distribuidos se adjuntan a [GitHub Releases](https://github.com/xilefvm/JAVA/releases) junto a sus sumas SHA-256.

## Problemas habituales

- **Maven indica que la versión 27 no es compatible.** Revisa el JDK que muestra `mvn -version` y corrige `JAVA_HOME` si apunta a otra versión.
- **El diálogo no ofrece horas.** Comprueba la fecha, los días de apertura, la duración del servicio y las reservas del recurso elegido. Si acabas de crear un recurso, verifica que esté marcado como disponible.
- **Aparece de nuevo el asistente o faltan las citas habituales.** Comprueba que ejecutas CitaVex desde el mismo perfil de Windows y que la ruta de SQLite coincide con la que usabas. Un archivo nuevo empieza con su propia configuración.
