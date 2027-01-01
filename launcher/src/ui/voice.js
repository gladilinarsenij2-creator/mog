// Голосовой чат Hit Launcher: напрямую между компьютерами игроков (WebRTC), без своего сервера.
// Договариваются через игру: мод передаёт короткие сообщения /msg «[MOG]V …». Слышат только игроки с MogLauncher.
(function () {
  const $ = (s) => document.querySelector(s);
  const ICE = { iceServers: [{ urls: ['stun:stun.l.google.com:19302', 'stun:stun1.l.google.com:19302'] }] };
  const CH = 180;
  let game = null, mic = null, micTrack = null, micGain = null, micAnalyser = null, ctx = null, micDest = null;
  const peers = new Map();      // ник → { pc, gain, pan, analyser, el, last, made }
  const parts = new Map();      // ник|тип|id → куски
  const helloAt = new Map();
  let lastGame = 0;
  const lc = (s) => String(s || '').toLowerCase();
  const AC = () => (ctx = ctx || new AudioContext());

  // ---------- сжатие SDP ----------
  async function pack(str) {
    const cs = new Blob([str]).stream().pipeThrough(new CompressionStream('deflate-raw'));
    const buf = new Uint8Array(await new Response(cs).arrayBuffer());
    let b = ''; for (const x of buf) b += String.fromCharCode(x);
    return btoa(b).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
  async function unpack(s) {
    const b = atob(s.replace(/-/g, '+').replace(/_/g, '/')); const u = new Uint8Array(b.length); for (let i = 0; i < b.length; i++) u[i] = b.charCodeAt(i);
    return new Response(new Blob([u]).stream().pipeThrough(new DecompressionStream('deflate-raw'))).text();
  }
  const send = (to, body) => enabled() && api.bridgeSend(to, body);
  async function sendSdp(to, type, desc) {
    const data = await pack(JSON.stringify({ t: desc.type, s: desc.sdp.split('\r\n').filter((l) => !/^a=(extmap|rtcp-fb|ssrc-group|msid-semantic)/.test(l)).join('\r\n') }));
    const id = Math.random().toString(36).slice(2, 6), n = Math.ceil(data.length / CH);
    for (let i = 0; i < n; i++) send(to, `${type} ${id} ${i + 1}/${n} ${data.slice(i * CH, (i + 1) * CH)}`);
  }
  function waitIce(pc) {
    return new Promise((res) => {
      if (pc.iceGatheringState === 'complete') return res();
      const t = setTimeout(res, 2500);
      pc.addEventListener('icegatheringstatechange', () => { if (pc.iceGatheringState === 'complete') { clearTimeout(t); res(); } });
    });
  }

  // ---------- микрофон ----------
  let micBusy = null, epoch = 0;
  const enabled=()=>hasGame()&&game?.inGame&&game.voiceOn&&Date.now()-lastGame<=3000;
  async function ensureMic() {
    if (!enabled()) return false;
    if (micTrack) return true;
    if (micBusy) return micBusy;
    micBusy = openMic().finally(() => (micBusy = null));
    return micBusy;
  }
  async function openMic() {
    try {
      const dev = $('#voMic').value || undefined;
      const turn=epoch;
      const stream = await navigator.mediaDevices.getUserMedia({ audio: { deviceId: dev ? { exact: dev } : undefined, echoCancellation: true, noiseSuppression: $('#voNoise').checked, autoGainControl: true } });
      if(turn!==epoch||!enabled()){stream.getTracks().forEach(t=>t.stop());return false;}
      mic=stream;
      const a = AC(), srcNode = a.createMediaStreamSource(mic);
      micGain = a.createGain(); micGain.gain.value = $('#voGain').value / 100;
      micAnalyser = a.createAnalyser(); micAnalyser.fftSize = 512;
      micDest = a.createMediaStreamDestination();
      srcNode.connect(micGain); micGain.connect(micAnalyser); micGain.connect(micDest);
      micTrack = micDest.stream.getAudioTracks()[0]; micTrack.enabled = false;
      for (const [, p] of peers) try { p.pc.getSenders().forEach((s) => (!s.track || s.track.kind==='audio') && s.replaceTrack(micTrack).catch(()=>{})); } catch {}
      listMics();
      return true;
    } catch (e) { stopMic();setStatus('Нет доступа к микрофону: ' + e.message); return false; }
  }
  function stopMic() {
    epoch++;
    try { mic?.getTracks().forEach(t=>t.stop());micTrack?.stop(); } catch {}
    try { micGain?.disconnect(); micAnalyser?.disconnect(); } catch {}
    mic=micTrack=micGain=micAnalyser=micDest=null;
  }
  function reset() {
    if(game||mic||micBusy||peers.size)stopMic();
    game=null;lastGame=0;
    for(const k of [...peers.keys()])drop(k);
    parts.clear();helloAt.clear();
  }
  window.addEventListener('hit:end-session',()=>{
    reset();if(ctx)ctx.close().catch(()=>{});ctx=null;
    $('#voLevel').style.width='0%';
  });
  async function listMics() {
    try {
      const d = (await navigator.mediaDevices.enumerateDevices()).filter((x) => x.kind === 'audioinput');
      const cur = $('#voMic').value;
      $('#voMic').replaceChildren(...d.map(x=>new Option(x.label || 'Микрофон',x.deviceId)));
      if (cur) $('#voMic').value = cur;
    } catch {}
  }
  $('#voMic').onchange = () => { stopMic(); if (game && game.voiceOn) ensureMic(); };
  $('#voNoise').onchange = $('#voMic').onchange;
  $('#voGain').oninput = (e) => { $('#voGainVal').textContent = e.target.value + '%'; if (micGain) micGain.gain.value = e.target.value / 100; };

  // ---------- соединения ----------
  function makePc(who) {
    const pc = new RTCPeerConnection(ICE);
    if (micTrack) pc.addTrack(micTrack, new MediaStream([micTrack])); else pc.addTransceiver('audio', { direction: 'sendrecv' });
    const p = { pc, last: Date.now(), made: Date.now() };
    pc.ontrack = (e) => {
      const a = AC();
      const el = new Audio(); el.srcObject = e.streams[0] || new MediaStream([e.track]); el.muted = true; el.play().catch(() => {}); // нужно Chromium, чтобы звук шёл в WebAudio
      const s = a.createMediaStreamSource(el.srcObject);
      p.gain = a.createGain(); p.pan = a.createStereoPanner(); p.analyser = a.createAnalyser(); p.analyser.fftSize = 512;
      s.connect(p.analyser); s.connect(p.gain); p.gain.connect(p.pan); p.pan.connect(a.destination); p.el = el;
    };
    pc.onconnectionstatechange = () => { if (['failed', 'closed'].includes(pc.connectionState)) drop(who); renderPeers(); };
    peers.set(who, p);
    return p;
  }
  function drop(who) { const p = peers.get(who); if (!p) return; try { p.pc.close(); } catch {} try { p.gain && p.gain.disconnect(); } catch {} peers.delete(who); }
  async function call(who) {
    if (peers.has(who)) return;
    const p = makePc(who);
    const offer = await p.pc.createOffer(); await p.pc.setLocalDescription(offer); await waitIce(p.pc);
    sendSdp(who, 'O', p.pc.localDescription);
  }
  async function onOffer(who, desc) {
    drop(who);
    const p = makePc(who);
    await p.pc.setRemoteDescription(desc);
    const ans = await p.pc.createAnswer(); await p.pc.setLocalDescription(ans); await waitIce(p.pc);
    sendSdp(who, 'A', p.pc.localDescription);
  }
  async function onMessage(who, body) {
    const w = lc(who); const me = lc(game && game.me);
    if (!enabled() || !/^[a-z0-9_]{1,16}$/i.test(w) || w===me) return;
    const turn=epoch;
    const sp = body.split(' ');
    if (sp[0] === 'H') { // «я с голосом» — меньший по алфавиту звонит
      if (peers.has(w) && peers.get(w).pc.connectionState === 'connected') return;
      if (me < w) call(w); else if (Date.now() - (helloAt.get(w) || 0) > 4000) { helloAt.set(w, Date.now()); send(who, 'H'); }
      return;
    }
    if ((sp[0] === 'O' || sp[0] === 'A') && sp.length >= 4) {
      const [type, id, nn, data] = sp; const [i, n] = nn.split('/').map(Number);
      if (!(n > 0 && n <= 30 && i >= 1 && i <= n)) return;
      const key = w + '|' + type + '|' + id; const arr = parts.get(key) || new Array(n).fill(null);
      arr[i - 1] = data; parts.set(key, arr);
      if (arr.some((x) => x === null)) return;
      parts.delete(key);
      try {
        const d = JSON.parse(await unpack(arr.join('')));
        if (turn!==epoch||!enabled())return;
        if (type === 'O') await onOffer(w, { type: 'offer', sdp: d.s + '\r\n' });
        else { const p = peers.get(w); if (p && p.pc.signalingState === 'have-local-offer') await p.pc.setRemoteDescription({ type: 'answer', sdp: d.s + '\r\n' }); }
      } catch (e) { console.warn('voice sdp', e); }
    }
  }

  // ---------- кто кого слышит ----------
  function candidates(g) {
    const me = lc(g.me), online = new Set((g.online || []).map(lc)), out = new Map();
    const squad = new Set((g.squad || []).map(lc));
    for (const s of squad) if (s !== me && online.has(s)) out.set(s, { squad: true });
    if (g.voiceMode === 0) {
      const mog = new Set((g.mog || []).map(lc));
      for (const [n, x, y, z] of g.near || []) {
        const l = lc(n); if (!mog.has(l) || l === me) continue;
        const d = Math.hypot(x - g.pos[0], y - g.pos[1], z - g.pos[2]);
        if (d <= (g.radius || 32) + 16 && !out.has(l)) out.set(l, { squad: false, pos: [x, y, z], d });
        else if (out.has(l)) out.get(l).pos = [x, y, z];
      }
    }
    return out;
  }
  function levelOf(an) { if (!an) return 0; const b = new Uint8Array(an.fftSize); an.getByteTimeDomainData(b); let s = 0; for (const v of b) s += (v - 128) * (v - 128); return Math.sqrt(s / b.length) / 128; }

  async function tick(g) {
    if (!hasGame())return;
    game = g; lastGame = Date.now();
    for (const c of g.cmd || []) if (window.MogMusic) MogMusic.command(c).catch(() => {});
    if(!enabled()){
      if(mic||micBusy||peers.size||parts.size||helloAt.size){reset();game=g;lastGame=Date.now();}
      return;
    }
    for (const [who, body] of g.inbox || []) onMessage(who, body);
    if (!(await ensureMic())||game!==g||!enabled()) return;
    if (ctx && ctx.state === 'suspended') ctx.resume().catch(() => {});
    micTrack.enabled = !!g.talk;
    const cand = candidates(g);
    // привет новым, отключаем ушедших
    for (const [w] of cand) if (!peers.has(w) && Date.now() - (helloAt.get(w) || 0) > 15000) { helloAt.set(w, Date.now()); send(w, 'H'); }
    for (const [w, p] of peers) {
      const c = cand.get(w);
      if (c) p.last = Date.now(); else if (Date.now() - p.last > 20000) { drop(w); continue; }
      if (p.pc.connectionState !== 'connected' && Date.now() - p.made > 30000) { drop(w); helloAt.delete(w); continue; }
      if (!p.gain) continue;
      let vol = (g.volume ?? 1), pan = 0;
      if (c && !c.squad && c.pos) {
        const dx = c.pos[0] - g.pos[0], dz = c.pos[2] - g.pos[2], d = Math.hypot(dx, c.pos[1] - g.pos[1], dz);
        vol *= Math.max(0, 1 - d / (g.radius || 32));
        const yaw = (g.pos[3] * Math.PI) / 180, rx = -Math.cos(yaw), rz = -Math.sin(yaw), h = Math.hypot(dx, dz) || 1;
        pan = Math.max(-1, Math.min(1, (dx * rx + dz * rz) / h)) * 0.8;
      } else if (!c) vol = 0;
      p.gain.gain.setTargetAtTime(vol, ctx.currentTime, 0.08); p.pan.pan.setTargetAtTime(pan, ctx.currentTime, 0.08);
    }
  }

  // ---------- состояние для игры и экрана ----------
  function setStatus(t) { $('#voStatus').textContent = t; }
  function renderPeers() {
    const rows = [...peers.entries()].map(([w, p]) => `<div class="vo-peer ${levelOf(p.analyser) > 0.04 ? 'talk' : ''}"><b>${w}</b><small>${{ connected: 'на связи', connecting: 'соединяюсь…', new: 'соединяюсь…', failed: 'не получилось (сеть)', disconnected: 'обрыв' }[p.pc.connectionState] || p.pc.connectionState}</small></div>`);
    $('#voPeers').innerHTML = rows.join('') || '<p class="hint">Пока никого. Рядом должны быть игроки с Hit Launcher или твоя команда.</p>';
  }
  setInterval(() => {
    if(!hasGame())return;
    const speaking = [...peers.entries()].filter(([, p]) => levelOf(p.analyser) > 0.04).map(([w]) => w);
    const ml = levelOf(micAnalyser);
    $('#voLevel').style.width = Math.min(100, ml * 400) + '%';
    if (Date.now() - lastGame > 3000) { reset(); setStatus('Нет связи с игровым модом Hit'); }
    else if (!game?.inGame) setStatus('Войди в мир, чтобы говорить');
    else if (!game.voiceOn) setStatus('Правый Shift → В игре → Голосовой чат');
    else setStatus(micTrack ? (game.talk ? '🎤 Ты говоришь' : `Готово. Говорить — зажми кнопку рации в игре`) : 'Включаю микрофон…');
    if (document.querySelector('#page-voice.active')) renderPeers();
    api.bridgeState({ music: window.MogMusic ? MogMusic.state() : { playing: false, title: '' }, speaking, voiceReady: !!micTrack });
  }, 250);
  api.onBridge((g) => tick(g).catch((e) => console.warn('voice', e)));
  window.initVoice = () => { listMics(); renderPeers(); };
})();
