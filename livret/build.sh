#!/bin/sh
# Génère les PDF du livret (A5, 16 pages) depuis livret.html.
#   ./build.sh          : livret_a5.pdf, « Pour ________ » à remplir à la main
#   ./build.sh Prénom   : en plus, livret_a5_pour_Prénom.pdf personnalisé (non suivi par git)
set -eu
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
pdf() { "$CHROME" --headless=new --disable-gpu --no-pdf-header-footer --print-to-pdf="$2" "file://$PWD/$1" 2>/dev/null; }

pdf livret.html livret_a5.pdf

if [ $# -ge 1 ]; then
  # Le HTML temporaire reste ici pour retrouver les images.
  sed -e "s|Pour <span class=\"ligne\"></span>|Pour $1|" \
      -e "s|<p>Cette boîte est à toi\.|<p>$1, cette boîte est à toi.|" livret.html > .livret_perso.tmp.html
  pdf .livret_perso.tmp.html "livret_a5_pour_$1.pdf"
  rm .livret_perso.tmp.html
fi
