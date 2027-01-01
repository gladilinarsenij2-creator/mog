// Шрифт лаунчера: больше 100 вариантов (шрифты Windows + шрифты, найденные на компьютере). Ничего не скачивается.
(function () {
  const BASE = ["Inter", "Rubik", "Segoe UI", "Segoe UI Light", "Segoe UI Semilight", "Segoe UI Semibold", "Segoe UI Black", "Segoe UI Variable", "Segoe UI Variable Display", "Segoe Print", "Segoe Script", "Segoe UI Historic", "Segoe UI Symbol", "Arial", "Arial Black", "Arial Narrow", "Bahnschrift", "Bahnschrift Light", "Bahnschrift SemiBold", "Bahnschrift Condensed", "Calibri", "Calibri Light", "Cambria", "Cambria Math", "Candara", "Candara Light", "Comic Sans MS", "Consolas", "Constantia", "Corbel", "Corbel Light", "Courier New", "Ebrima", "Franklin Gothic Medium", "Gabriola", "Gadugi", "Georgia", "Impact", "Ink Free", "Javanese Text", "Leelawadee UI", "Lucida Console", "Lucida Sans Unicode", "Malgun Gothic", "Microsoft Himalaya", "Microsoft JhengHei", "Microsoft New Tai Lue", "Microsoft PhagsPa", "Microsoft Sans Serif", "Microsoft Tai Le", "Microsoft YaHei", "Microsoft Yi Baiti", "MingLiU-ExtB", "Mongolian Baiti", "MS Gothic", "MS PGothic", "MS UI Gothic", "MV Boli", "Myanmar Text", "Nirmala UI", "Palatino Linotype", "Sitka Text", "Sitka Heading", "Sitka Display", "Sitka Banner", "Sitka Small", "Sitka Subheading", "SimSun", "NSimSun", "Sylfaen", "Tahoma", "Times New Roman", "Trebuchet MS", "Verdana", "Yu Gothic", "Yu Gothic UI", "Yu Mincho", "Cascadia Code", "Cascadia Mono", "Century Gothic", "Book Antiqua", "Bookman Old Style", "Garamond", "Monotype Corsiva", "Century", "Century Schoolbook", "Gill Sans MT", "Rockwell", "Rockwell Condensed", "Tw Cen MT", "Lucida Bright", "Lucida Calligraphy", "Lucida Fax", "Lucida Handwriting", "Lucida Sans", "Lucida Sans Typewriter", "Bodoni MT", "Bradley Hand ITC", "Britannic Bold", "Brush Script MT", "Castellar", "Colonna MT", "Copperplate Gothic Bold", "Curlz MT", "Edwardian Script ITC", "Elephant", "Engravers MT", "Felix Titling", "Footlight MT Light", "Forte", "Freestyle Script", "French Script MT", "Gigi", "Goudy Old Style", "Haettenschweiler", "Harlow Solid Italic", "Harrington", "High Tower Text", "Imprint MT Shadow", "Jokerman", "Juice ITC", "Kristen ITC", "Kunstler Script", "Magneto", "Maiandra GD", "Matura MT Script Capitals", "Mistral", "Modern No. 20", "Niagara Solid", "OCR A Extended", "Old English Text MT", "Onyx", "Palace Script MT", "Papyrus", "Parchment", "Perpetua", "Playbill", "Poor Richard", "Pristina", "Rage Italic", "Ravie", "Script MT Bold", "Showcard Gothic", "Snap ITC", "Stencil", "Tempus Sans ITC", "Viner Hand ITC", "Vivaldi", "Vladimir Script", "Wide Latin", "Agency FB", "Algerian", "Arial Rounded MT Bold", "Baskerville Old Face", "Bauhaus 93", "Bell MT", "Berlin Sans FB", "Bernard MT Condensed", "Blackadder ITC", "Calisto MT", "Centaur", "Chiller", "Cooper Black", "Eras Medium ITC", "Gloucester MT Extra Condensed", "Informal Roman", "MS Reference Sans Serif", "Segoe MDL2 Assets"];
  const KEY = 'hitFont';
  function apply(name) {
    let st = document.getElementById('hitFontStyle');
    if (!st) { st = document.createElement('style'); st.id = 'hitFontStyle'; document.head.appendChild(st); }
    st.textContent = name ? `body, button, input, textarea, select, h1, h2, h3, h4, p, span, b, small, label, a, div, li { font-family: "${name.replace(/"/g, '')}", 'Inter', 'Segoe UI', sans-serif; }` : '';
  }
  try { apply(localStorage.getItem(KEY) || ''); } catch {}
  async function allFonts() {
    let list = BASE.slice();
    try {
      if (window.queryLocalFonts) {
        const local = await window.queryLocalFonts();
        for (const f of local) if (!list.includes(f.family)) list.push(f.family);
      }
    } catch {}
    return list;
  }
  async function openPicker() {
    const cur = (() => { try { return localStorage.getItem(KEY) || 'Rubik'; } catch { return 'Rubik'; } })();
    const wrap = document.createElement('div');
    wrap.className = 'font-picker';
    wrap.innerHTML = `<div class="fp-box"><div class="fp-head"><b>Шрифт лаунчера</b><input class="fp-q" placeholder="Поиск шрифта…"><button class="fp-x">✕</button></div><div class="fp-n"></div><div class="fp-list"></div><div class="fp-foot"><button class="fp-reset">Вернуть обычный</button></div></div>`;
    document.body.appendChild(wrap);
    const fonts = await allFonts();
    const listEl = wrap.querySelector('.fp-list'), q = wrap.querySelector('.fp-q'), n = wrap.querySelector('.fp-n');
    function render() {
      const s = q.value.trim().toLowerCase();
      const items = fonts.filter((f) => !s || f.toLowerCase().includes(s));
      n.textContent = `Шрифтов: ${items.length}`;
      listEl.innerHTML = '';
      for (const f of items) {
        const b = document.createElement('button');
        b.className = 'fp-item' + (f === cur ? ' on' : '');
        b.style.fontFamily = `"${f}", sans-serif`;
        b.innerHTML = `<span>${f}</span><small style="font-family:'${f.replace(/'/g, '')}', sans-serif">Hit Launcher — Привет, игрок 123</small>`;
        b.onclick = () => { try { localStorage.setItem(KEY, f); } catch {} apply(f); const lbl = document.getElementById('fontName'); if (lbl) lbl.textContent = f; wrap.remove(); };
        listEl.appendChild(b);
      }
    }
    q.oninput = render; render(); q.focus();
    wrap.querySelector('.fp-x').onclick = () => wrap.remove();
    wrap.querySelector('.fp-reset').onclick = () => { try { localStorage.removeItem(KEY); } catch {} apply(''); const lbl = document.getElementById('fontName'); if (lbl) lbl.textContent = 'Обычный'; wrap.remove(); };
    wrap.onclick = (e) => { if (e.target === wrap) wrap.remove(); };
  }
  window.addEventListener('DOMContentLoaded', () => {
    const btn = document.getElementById('fontPick'); if (btn) btn.onclick = openPicker;
    const lbl = document.getElementById('fontName'); if (lbl) { try { lbl.textContent = localStorage.getItem(KEY) || 'Обычный'; } catch {} }
  });
})();
