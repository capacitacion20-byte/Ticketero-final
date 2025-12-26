#!/bin/bash

# Setup script para entorno Java CDK
echo "=== SETUP ENTORNO JAVA CDK ==="

# Cargar SDKMAN
export SDKMAN_DIR="$HOME/.sdkman"
[[ -s "$SDKMAN_DIR/bin/sdkman-init.sh" ]] && source "$SDKMAN_DIR/bin/sdkman-init.sh"

# Verificar Java y Maven
echo "Java version:"
java -version

echo "Maven version:"
mvn -version

# Compilar proyecto CDK
echo "Compilando proyecto CDK..."
cd ticketero-infra
mvn clean compile

echo "=== ENTORNO LISTO ==="
echo "Para usar CDK:"
echo "1. Instalar AWS CLI: curl 'https://awscli.amazonaws.com/AWSCLIV2.pkg' -o 'AWSCLIV2.pkg' && sudo installer -pkg AWSCLIV2.pkg -target /"
echo "2. Configurar AWS: aws configure"
echo "3. Usar CDK con Java: mvn exec:java"