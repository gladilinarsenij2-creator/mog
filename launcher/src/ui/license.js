// Экран входа по ключу + админка выдачи ключей (Ctrl+Shift+K для админа)
(() => {
  const css = `#licGate,#licAdm{position:fixed;inset:0;z-index:9999;background:rgba(14,13,18,.97);display:flex;align-items:center;justify-content:center;font-family:inherit}
  .lic-box{width:460px;background:#1f1e25;border:1px solid rgba(255,255,255,.07);border-radius:18px;padding:30px;color:#ecebf1;text-align:center}
  .lic-box h2{margin:0 0 6px;font-size:22px}.lic-box p{color:#8d8a9b;margin:0 0 18px;font-size:13.5px}
  .lic-box input,.lic-box textarea{width:100%;box-sizing:border-box;background:#26252d;border:1px solid rgba(255,255,255,.08);border-radius:12px;padding:12px;color:#fff;font:inherit;font-size:13px;outline:none}
  .lic-box textarea{height:150px;resize:none;font-family:monospace;font-size:11px}
  .lic-box button{border:0;border-radius:12px;padding:11px 16px;font:inherit;font-weight:600;cursor:pointer;background:#8b5cf6;color:#fff;margin-top:12px}
  .lic-box .ghost{background:transparent;color:#8d8a9b;font-weight:500;font-size:12.5px}.lic-row{display:flex;gap:8px;justify-content:center}.lic-row button{flex:1}
  .lic-err{color:#f87171;font-size:13px;min-height:18px;margin-top:10px}`;
  const st = document.createElement('style'); st.textContent = css; document.head.appendChild(st);
  const el = (h) => { const d = document.createElement('div'); d.innerHTML = h; return d.firstElementChild; };
  function gate(expired) {
    const g = el(`<div id="licGate"><div class="lic-box"><h2>🔒 Hit Launcher</h2><p>${expired ? 'Срок ключа закончился. Введи новый ключ.' : 'Введи ключ доступа, чтобы войти.'}</p>
      <input id="licKey" placeholder="MOG-XXXXXX-XXXXXX-…" spellcheck="false"/><button id="licGo" style="width:100%">Войти</button><div class="lic-err" id="licErr"></div>
      <button class="ghost" id="licAdmin">Я админ — выбрать файл ключа</button></div></div>`);
    document.body.appendChild(g);
    const done = (s) => { if (s.ok) g.remove(); return s.ok; };
    g.querySelector('#licGo').onclick = async () => { const s = await api.licActivate(g.querySelector('#licKey').value); if (!done(s)) g.querySelector('#licErr').textContent = s.err || 'Неверный ключ'; };
    g.querySelector('#licKey').onkeydown = (e) => { if (e.key === 'Enter') g.querySelector('#licGo').click(); };
    g.querySelector('#licAdmin').onclick = async () => { if (!done(await api.licImportAdmin())) g.querySelector('#licErr').textContent = 'Это не админ-ключ'; };
  }
  function admin() {
    if (document.getElementById('licAdm')) return;
    const a = el(`<div id="licAdm"><div class="lic-box"><h2>👑 Выдача ключей</h2><p>Ключ одноразовый по смыслу: отдай его одному человеку. Срок считается с момента создания.</p>
      <div class="lic-row"><button data-d="30">1 месяц</button><button data-d="90">3 месяца</button><button data-d="0">Навсегда</button></div>
      <div class="lic-row"><input id="licN" type="number" min="1" max="50" value="1" style="width:90px;flex:0 0 90px;margin-top:12px" title="Сколько ключей"/></div>
      <textarea id="licOut" readonly placeholder="Здесь появятся ключи" style="margin-top:12px"></textarea>
      <div class="lic-row"><button id="licCopy">Копировать</button><button class="ghost" id="licClose">Закрыть</button></div></div></div>`);
    document.body.appendChild(a);
    a.querySelectorAll('[data-d]').forEach((b) => b.onclick = async () => { const r = await api.licGen(+b.dataset.d, +a.querySelector('#licN').value || 1); a.querySelector('#licOut').value = r.ok ? r.keys.join('\n\n') : r.err; });
    a.querySelector('#licCopy').onclick = () => navigator.clipboard.writeText(a.querySelector('#licOut').value);
    a.querySelector('#licClose').onclick = () => a.remove();
  }
  const check = async () => { const s = await api.licStatus(); if (!s.ok && !document.getElementById('licGate')) gate(s.expired); return s; };
  window.addEventListener('DOMContentLoaded', check);
  setInterval(check, 10 * 60 * 1000);
  window.addEventListener('keydown', async (e) => { if (e.ctrlKey && e.shiftKey && e.code === 'KeyK') { const s = await api.licStatus(); if (s.admin) admin(); } });
})();
