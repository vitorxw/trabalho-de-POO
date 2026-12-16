#!/bin/sh
# Compila e abre o programa sem o NetBeans. Precisa do JDK 8 ou mais novo.
# Uso: sh rodar-linux-mac.sh            abre a janela
#      sh rodar-linux-mac.sh terminal   versao de terminal
#      sh rodar-linux-mac.sh testes     roda a classe Testes
cd "$(dirname "$0")" || exit 1
if ! command -v javac >/dev/null 2>&1; then
  echo "Nao encontrei o javac. Instale o JDK 8 ou mais novo e tente de novo."
  exit 1
fi
mkdir -p out
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d out src/main/java/missaotello/*.java || exit 1
case "$1" in
  terminal) exec java -Dfile.encoding=UTF-8 -cp out missaotello.Main ;;
  testes)   exec java -Dfile.encoding=UTF-8 -cp out missaotello.Testes ;;
  *)        exec java -Dfile.encoding=UTF-8 -cp out missaotello.TelaMissao ;;
esac
