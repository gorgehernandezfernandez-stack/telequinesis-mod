#!/bin/sh
# Mac y Linux. Necesita Java 17 instalado (https://adoptium.net).
cd "$(dirname "$0")" || exit 1
chmod +x gradlew
./gradlew build --no-daemon || exit 1
mkdir -p LISTO && cp build/libs/*.jar LISTO/
echo "Listo: el mod esta en la carpeta LISTO"
