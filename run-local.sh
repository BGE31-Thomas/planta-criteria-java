#!/usr/bin/env bash

set -e

cd "$(dirname "$0")"

CONFIG_FILE="$HOME/.config/planta-criteria/secrets.properties"

if [ ! -r "$CONFIG_FILE" ]; then
    echo "Erreur : fichier de configuration inaccessible."
    exit 1
fi

export SPRING_CONFIG_ADDITIONAL_LOCATION="file:${CONFIG_FILE}"

exec mvn spring-boot:run \
    -Dspring-boot.run.profiles=local