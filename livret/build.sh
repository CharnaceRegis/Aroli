#!/bin/sh
# Génère les PDF du livret (8 pages A5) depuis livret.html.
#   ./build.sh          : livret_a5.pdf (une page A5 par page) et livret_a5_cahier.pdf,
#                         « Pour ________ » à remplir à la main
#   ./build.sh Prénom   : en plus, les deux mêmes PDF personnalisés (non suivis par git)
# Le cahier se lit comme un livre : A4 paysage, recto-verso « retourner sur le bord court »,
# 100 % (sans ajustement), puis plier la pile des 2 feuilles en deux.
set -eu
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
pdf() { "$CHROME" --headless=new --disable-gpu --no-pdf-header-footer --print-to-pdf="$2" "file://$PWD/$1" 2>/dev/null; }

# Imposition : range les pages deux par deux sur des faces A4, dans l'ordre du pliage.
# Le nombre de pages doit être un multiple de 4.
cahier() {
  { sed '/<\/body>/,$d' "$1"
    cat <<'EOF'
<style>
  @page { size: 297mm 210mm; }
  .face { width: 297mm; height: 210mm; display: flex; justify-content: center; overflow: hidden; break-after: page; }
  .face .page { flex: none; break-after: auto; page-break-after: auto; }
</style>
<script>
  const pages = [...document.querySelectorAll('.page')];
  const n = pages.length;
  for (let i = 0; i < n / 2; i++) {
    const face = document.body.appendChild(document.createElement('div'));
    face.className = 'face';
    const paire = [pages[n - 1 - i], pages[i]];
    face.append(...(i % 2 ? paire.reverse() : paire));
  }
</script>
</body>
</html>
EOF
  } > .livret_cahier.tmp.html
  pdf .livret_cahier.tmp.html "$2"
  rm .livret_cahier.tmp.html
}

pdf livret.html livret_a5.pdf
cahier livret.html livret_a5_cahier.pdf

if [ $# -ge 1 ]; then
  # Le HTML temporaire reste ici pour retrouver les images.
  sed -e "s|Pour <span class=\"ligne\"></span>|Pour $1|" \
      -e "s|<p>Cette boîte est à toi\.|<p>$1, cette boîte est à toi.|" livret.html > .livret_perso.tmp.html
  pdf .livret_perso.tmp.html "livret_a5_pour_$1.pdf"
  cahier .livret_perso.tmp.html "livret_a5_pour_$1_cahier.pdf"
  rm .livret_perso.tmp.html
fi
