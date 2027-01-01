// Что сейчас играет на компьютере (Яндекс Музыка, браузер, Spotify и т.д.) через системные медиа-элементы Windows (SMTC).
// Ничего не уходит в интернет: читаем только то, что Windows показывает в своей плашке громкости.
const { spawn } = require('child_process');
const fs = require('fs');
const path = require('path');
const os = require('os');

const PS = String.raw`
$ErrorActionPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation` + '`' + String.raw`1' })[0]
function Await($op, [Type]$t) { $task = $asTask.MakeGenericMethod($t).Invoke($null, @($op)); $null = $task.Wait(3000); $task.Result }
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
if (-not $mgr) { '{"err":"no smtc"}'; exit }
$cmdFile = Join-Path $env:TEMP 'hit-media-cmd.txt'
$last = ''
$beat = 0
$artKey = ''
$artFile = ''
function SaveArt($p) {
  try {
    if (-not $p.Thumbnail) { return '' }
    $null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]
    $st = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
    if (-not $st) { return '' }
    $ns = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($st)
    $f = Join-Path $env:TEMP ('hit-art-' + [guid]::NewGuid().ToString('N').Substring(0, 8) + '.img')
    $fs = [System.IO.File]::Create($f); $ns.CopyTo($fs); $fs.Close(); $ns.Close()
    return $f
  } catch { return '' }
}
function Pick() {
  $all = @($mgr.GetSessions())
  $play = $all | Where-Object { $_.GetPlaybackInfo().PlaybackStatus -eq 4 }
  $ya = $all | Where-Object { $_.SourceAppUserModelId -match 'yandex|Yandex' }
  if ($play) { $y = $play | Where-Object { $_.SourceAppUserModelId -match 'yandex|Yandex' }; if ($y) { return @($y)[0] }; return @($play)[0] }
  if ($ya) { return @($ya)[0] }
  return $mgr.GetCurrentSession()
}
while ($true) {
  if (Test-Path $cmdFile) {
    $cmds = @(Get-Content $cmdFile -ErrorAction SilentlyContinue); Remove-Item $cmdFile -Force -ErrorAction SilentlyContinue
    $s = Pick
    if ($s) { foreach ($c in $cmds) {
      switch ("$c".Trim()) {
        'toggle' { $null = Await ($s.TryTogglePlayPauseAsync()) ([bool]) }
        'next'   { $null = Await ($s.TrySkipNextAsync()) ([bool]) }
        'prev'   { $null = Await ($s.TrySkipPreviousAsync()) ([bool]) }
      }
    } }
    $last = ''
  }
  $s = Pick
  $o = @{ has = $false }
  if ($s) {
    $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
    $pb = $s.GetPlaybackInfo()
    $tl = $s.GetTimelineProperties()
    $playing = ($pb.PlaybackStatus -eq 4)
    $pos = $tl.Position.TotalSeconds
    if ($playing -and $tl.LastUpdatedTime.Year -gt 2000) { $pos += ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalSeconds }
    $dur = ($tl.EndTime - $tl.StartTime).TotalSeconds
    if ($dur -gt 0 -and $pos -gt $dur) { $pos = $dur }
    $k = "$($p.Title)|$($p.Artist)"
    if ($p -and $p.Title -and $k -ne $artKey) {
      $artKey = $k
      if ($artFile) { Remove-Item $artFile -Force -ErrorAction SilentlyContinue }
      $artFile = SaveArt $p
    }
    $o = @{ has = [bool]($p -and $p.Title); art = "$artFile"; title = "$($p.Title)"; artist = "$($p.Artist)"; app = "$($s.SourceAppUserModelId)"; playing = $playing; pos = [math]::Round($pos, 1); dur = [math]::Round($dur, 1) }
  }
  $j = ConvertTo-Json $o -Compress
  $beat++
  if ($j -ne $last -or $beat % 10 -eq 0) { [Console]::Out.WriteLine($j); [Console]::Out.Flush(); $last = $j }
  Start-Sleep -Milliseconds 400
}
`;

let proc = null, state = { has: false }, buf = '', restarts = 0, stamp = 0, lastErr = '';

let retry;
function start(reset=true) {
  if(reset){clearTimeout(retry);restarts=0;}
  if (process.platform !== 'win32' || proc) return;
  const file = path.join(os.tmpdir(), 'hit-media.ps1');
  try { fs.writeFileSync(file, '﻿' + PS, 'utf8'); } catch { return; }
  proc = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-File', file], { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
  const child=proc;
  proc.stderr.on('data', (d) => { lastErr = String(d).slice(0, 300); });
  proc.stdout.setEncoding('utf8');
  proc.stdout.on('data', (d) => {
    if(proc!==child)return;
    buf += d;
    let i;
    while ((i = buf.indexOf('\n')) >= 0) {
      const line = buf.slice(0, i).trim(); buf = buf.slice(i + 1);
      if (!line.startsWith('{')) continue;
      try { const j = JSON.parse(line); if (!j.err) { state = j; stamp = Date.now(); } } catch {}
    }
  });
  proc.on('exit', () => { if(proc!==child)return;proc = null; state = { has: false };buf=''; if (restarts++ < 5) retry=setTimeout(()=>start(false),3000); });
  proc.on('error', () => { if(proc===child)proc=null; });
}

/** Текущий трек: { has, title, artist, app, playing, pos, dur } (pos сдвигаем, пока играет). */
function get() {
  if (!state.has || Date.now() - stamp > 15000) return { has: false };
  const s = { ...state };
  if (s.playing && stamp) { s.pos = Math.min(s.dur || 1e9, (s.pos || 0) + (Date.now() - stamp) / 1000); }
  const a = (s.app || '').toLowerCase();
  s.source = a.includes('yandex') ? 'Яндекс Музыка' : a.includes('spotify') ? 'Spotify' : a.includes('chrome') || a.includes('msedge') || a.includes('firefox') || a.includes('opera') || a.includes('browser') ? 'Браузер' : 'Плеер';
  return s;
}

function command(c) {
  if (!proc || !['toggle', 'next', 'prev'].includes(c)) return false;
  try { fs.appendFileSync(path.join(os.tmpdir(), 'hit-media-cmd.txt'), c + '\r\n'); return true; } catch { return false; }
}

function stop() { try { proc && proc.kill(); } catch {} proc = null; restarts = 99;clearTimeout(retry);buf='';stamp=0;state={has:false}; }

function debug() { return { running: !!proc, lastErr, state, age: stamp ? Date.now() - stamp : -1 }; }
module.exports = { start, get, command, stop, debug };
