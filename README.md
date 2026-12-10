# ☕ JAVA

Colección de proyectos escritos en Java. Aquí tienen cabida las **aplicaciones de escritorio con JavaFX**, los **servicios y API con Spring Boot** y las **herramientas de línea de comandos**. El repositorio reúne proyectos Java sin un frontend web independiente.

Cada proyecto vive en su propia carpeta y documenta sus requisitos, configuración y forma de ejecución.

[Proyectos](#proyectos) · [Ejecutar desde el código](#ejecutar-desde-el-código) · [Estructura](#estructura) · [Contribuir](#contribuir)

## Proyectos

### CitaVex · Agenda de escritorio

Agenda para pequeños negocios con clientes, servicios, profesionales y puestos. Permite reservar y reprogramar citas, consultar el historial de cada cliente y recuperar copias cifradas. Usa **JavaFX** para la interfaz y **SQLite** para guardar los datos en el equipo.

[![Agenda de CitaVex con citas de ejemplo y columnas por profesional](CitaVex/docs/imagenes/agenda.png)](CitaVex/README.md)

**Versión 1.0.0.** Los instaladores incluyen Java.

- [Windows x64 (.msi)](https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/CitaVex-1.0.0.msi)
- [Linux x64 (.deb)](https://github.com/xilefvm/JAVA/releases/download/citavex-v1.0.0/citavex_1.0.0_amd64.deb)
- [Guía de instalación, uso y desarrollo](CitaVex/README.md)
- [Publicación y sumas SHA-256](https://github.com/xilefvm/JAVA/releases/tag/citavex-v1.0.0)

## Ejecutar desde el código

Para CitaVex necesitas **JDK 27**, **Maven** y una sesión gráfica para abrir la aplicación. Comprueba con `mvn -version` que Maven utiliza el JDK indicado por `JAVA_HOME`.

```bash
git clone https://github.com/xilefvm/JAVA.git
cd JAVA/CitaVex
mvn javafx:run
```

Para ejecutar las pruebas desde `CitaVex/`, usa `mvn test`. La suite comprueba reglas de negocio, persistencia, arquitectura y flujos de interfaz con JavaFX. Maven genera los informes en `target/`.

Los futuros proyectos Spring Boot indicarán en su propio README la versión de Java, la configuración, los servicios necesarios y el comando de arranque.

## Estructura

```text
JAVA/
├── CitaVex/
│   ├── docs/       # Capturas y material de documentación
│   ├── scripts/    # Empaquetado de Windows y Linux
│   ├── src/        # Aplicación, recursos y pruebas
│   ├── pom.xml     # Dependencias y compilación Maven
│   └── README.md   # Guía del proyecto
├── .gitignore
└── README.md
```

En CitaVex, los controladores JavaFX gestionan la interacción, los servicios aplican las reglas de la agenda y los repositorios acceden a SQLite mediante JDBC. Su configuración y datos de negocio se guardan en la carpeta local del usuario. Los archivos generados, las bases locales y las copias se excluyen del control de versiones.

## Contribuir

1. Crea una rama desde `main` para el cambio.
2. Ejecuta las pruebas del proyecto que has modificado y actualiza su documentación si cambia el uso o la configuración.
3. Escribe un commit descriptivo, por ejemplo `docs: explica la recuperación de copias`.
4. Abre un pull request indicando el cambio y cómo verificarlo.

## Licencia

El repositorio declara la licencia MIT. El archivo con el texto de la licencia está pendiente de incorporarse.

---

Mantenido por **Fèlix**.
