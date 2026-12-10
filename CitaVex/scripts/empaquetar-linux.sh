#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
jpackage="${JAVA_HOME:?Configura JAVA_HOME con la ruta del JDK 27}/bin/jpackage"
maven="${MAVEN:-mvn}"
opciones_maven=(-B -Djansi.mode=strip)
for argumento in "$@"; do
    case "$argumento" in
        --sin-pruebas) opciones_maven+=(-DskipTests) ;;
        --sin-conexion) opciones_maven+=(-o) ;;
        *) printf 'Opción desconocida: %s\n' "$argumento" >&2; exit 2 ;;
    esac
done

if [[ "$(uname -s)" != Linux ]]; then
    printf 'Ejecuta este script en Linux.\n' >&2
    exit 1
fi
command -v fakeroot >/dev/null || { printf 'Instala fakeroot para generar el DEB.\n' >&2; exit 1; }

mkdir -p target/distribucion
distribucion="$(pwd)/target/distribucion"
trabajo="$(mktemp -d "$distribucion/compilacion-XXXXXXXX")"
entrada="$trabajo/jars"
mkdir "$entrada"

version_maven="$("$maven" "${opciones_maven[@]}" -q -DforceStdout \
    org.apache.maven.plugins:maven-help-plugin:3.5.1:evaluate -Dexpression=project.version)"
version="${version_maven%%-*}"
jar="citavex-$version_maven.jar"
"$maven" "${opciones_maven[@]}" package \
    org.apache.maven.plugins:maven-dependency-plugin:3.11.0:copy-dependencies \
    -DincludeScope=runtime "-DoutputDirectory=$entrada"
cp "target/$jar" "$entrada/"

"$jpackage" --type deb --name CitaVex --app-version "$version" --vendor CitaVex \
    --description 'Agenda de citas para pequeños negocios' --input "$entrada" --dest "$distribucion" \
    --main-jar "$jar" --main-class com.citavex.Launcher \
    --add-modules java.desktop,java.sql,java.naming,java.management,java.scripting,jdk.unsupported \
    --java-options '--enable-native-access=ALL-UNNAMED' --linux-package-name citavex --linux-shortcut
printf 'Paquete DEB generado en %s\n' "$distribucion"
