class HitToasts {
  constructor(root, config) {
    this.root = root;
    this.live = new Map();
    this.wait = [];
    this.configure(config);
  }
  configure(c) {
    this.c = c;
    const r = this.root, p = c.position;
    r.dataset.pos = p;
    r.style.cssText = `--gap:${c.gap}px;--m:${c.margin}px;--w:${c.width}px;
      --h:${c.height}px;--pad:${c.padding}px;--r:${c.radius}px;
      --blur:${c.blur}px;--alpha:${c.opacity * 100}%;--glow:${c.glow * 100}%;
      --ms:${320 / c.speed}ms;--ease:${c.easing};--delay:${c.delay}ms;
      font:${c.weight} ${c.size}px/1.35 "${c.family}",sans-serif`;
    for (const item of [...this.live.values()]) {
      if (this.live.size > c.max) {
        clearTimeout(item.timer);
        item.el.remove();
        this.live.delete(item.id);
        this.wait.unshift(item);
      } else this.paint(item);
    }
    this.pump();
  }
  show(text, type = 'info', id = crypto.randomUUID(), value = null) {
    const old = this.live.get(id) || this.wait.find(x => x.id === id);
    const item = Object.assign(old || {}, { id, text, type, value });
    if (!old) this.wait.push(item);
    if (this.live.has(id)) this.paint(item);
    this.pump();
    return id;
  }
  pump() {
    const rank = ['error','warning','success','info','progress','loading'];
    if (this.c.queue === 'priority')
      this.wait.sort((a,b) => rank.indexOf(a.type) - rank.indexOf(b.type));
    if (this.wait.length > 64) this.wait.splice(this.c.queue === 'priority' ? 64 : 0, 1);
    while (this.live.size < this.c.max && this.wait.length) {
      const item = this.c.queue === 'latest' ? this.wait.pop() : this.wait.shift();
      const el = item.el = document.createElement('article');
      el.innerHTML = '<i></i><span></span><small></small><button aria-label="Закрыть">×</button><b></b>';
      el.querySelector('button').onclick = () => this.close(item.id);
      this.live.set(item.id, item);
      this.paint(item);
      this.root.append(el);
    }
  }
  paint(item) {
    const { el, type, text, value } = item;
    el.dataset.type = type;
    el.setAttribute('role', type === 'error' ? 'alert' : 'status');
    this.c.colors[type].forEach((v,i) => el.style.setProperty('--c'+i, v));
    el.children[0].textContent = {success:'✓',error:'×',warning:'!',info:'i',loading:'↓',progress:'↓'}[type];
    el.children[1].textContent = text;
    el.children[1].title = text;
    const pct = Math.round(Math.max(0, Math.min(1, value)) * 100);
    el.children[2].textContent = value == null ? '' : pct + '%';
    el.children[4].style.width = value == null ? '32%' : pct + '%';
    clearTimeout(item.timer);
    item.timer = setTimeout(() => this.close(item.id), this.c.duration + this.c.delay);
  }
  close(id) {
    this.wait = this.wait.filter(x => x.id !== id);
    const item = this.live.get(id);
    if (!item) return;
    clearTimeout(item.timer);
    this.live.delete(id);
    const el = item.el;
    el.animate([{opacity:1},{opacity:0,transform:'scale(.94)'}],
      {duration:170 / this.c.speed,fill:'forwards'}).finished
      .finally(() => { el.remove(); this.pump(); });
  }
  badge(button, count) {
    if (!button) return;
    let b = button.querySelector('.hit-count');
    if (!count) return b?.remove();
    if (!b) {
      b = document.createElement('span');
      b.className = 'hit-count';
      button.append(b);
    }
    b.textContent = count > 99 ? '99+' : String(count);
    b.animate([{transform:'scale(.4)',opacity:0},{transform:'scale(1.12)'},{transform:'scale(1)',opacity:1}],220);
  }
}
