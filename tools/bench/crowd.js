// 많은 인원을 흉내 내는 가벼운 봇입니다. 응답이 꼭 필요한 작은 패킷만 읽고, 압축된 큰 패킷은 풀지 않고 버립니다.
// 사용법: node crowd.js 포트   (표준 입력: "join 100"은 총 100명까지 접속, "move"는 이동 시작, "stop", "quit")
const net = require('net')
const data = require('minecraft-data')('1.21.11')
const port = Number(process.argv[2])
const ids = (state, dir) => Object.fromEntries(Object.entries(data.protocol[state][dir].types.packet[1][0].type[1].mappings).map(([k, v]) => [v, Number(k)]))
const S2C = { login: ids('login', 'toClient'), configuration: ids('configuration', 'toClient'), play: ids('play', 'toClient') }
const C2S = { login: ids('login', 'toServer'), configuration: ids('configuration', 'toServer'), play: ids('play', 'toServer') }
const bots = []
let moving = false; let bytes = 0; let packets = 0

const varint = n => { const o = []; n >>>= 0; do { let b = n & 127; n >>>= 7; if (n) b |= 128; o.push(b) } while (n); return Buffer.from(o) }
const str = s => { const b = Buffer.from(s); return Buffer.concat([varint(b.length), b]) }
let pos = 0
function readVar (b) { let r = 0; let s = 0; let x; do { if (pos >= b.length) return -1; x = b[pos++]; r |= (x & 127) << s; s += 7 } while (x & 128); return r }

class Bot {
  constructor (i) {
    this.i = i; this.state = 'login'; this.compressed = false; this.rest = null; this.home = null; this.t = Math.floor(Math.random() * 400)
    this.sock = net.connect(port, '127.0.0.1'); this.sock.setNoDelay(true)
    this.sock.on('connect', () => {
      const p = Buffer.alloc(2); p.writeUInt16BE(port)
      this.raw(0, varint(data.version.version), str('127.0.0.1'), p, varint(2))
      this.raw(C2S.login.login_start, str('Bot' + String(i).padStart(3, '0')), Buffer.alloc(16, i + 1))
    })
    this.sock.on('data', d => this.data(d))
    this.sock.on('error', e => console.log('ERROR', i, e.message))
    this.sock.on('close', () => { this.home = null; this.state = 'closed'; console.log('END', i) })
  }

  raw (id, ...parts) {
    let body = Buffer.concat([varint(id), ...parts])
    if (this.compressed) body = Buffer.concat([Buffer.from([0]), body])
    if (this.sock.writable) this.sock.write(Buffer.concat([varint(body.length), body]))
  }

  send (name, ...parts) { this.raw(C2S[this.state][name], ...parts) }

  data (d) {
    bytes += d.length
    let b = this.rest ? Buffer.concat([this.rest, d]) : d
    this.rest = null; let at = 0
    while (at < b.length) {
      pos = at; const len = readVar(b)
      if (len < 0 || pos + len > b.length) { this.rest = b.subarray(at); break }
      const start = pos; at = pos + len; packets++
      if (this.compressed && readVar(b) !== 0) continue
      const id = readVar(b)
      this.packet(id, b.subarray(pos, start + len))
    }
  }

  packet (id, b) {
    const s = S2C[this.state]
    if (this.state === 'login') {
      if (id === s.compress) this.compressed = true
      else if (id === s.success) {
        this.send('login_acknowledged'); this.state = 'configuration'
        this.send('settings', str('ko_kr'), Buffer.from([8, 0, 1, 127, 1, 0, 1, 0]))
      } else if (id === s.disconnect) console.log('KICK', this.i, b.toString().slice(0, 200))
      return
    }
    if (id === s.keep_alive) return this.send('keep_alive', b)
    if (id === s.ping) return this.send('pong', b)
    if (this.state === 'configuration') {
      if (id === s.select_known_packs) this.send('select_known_packs', varint(0))
      else if (id === s.finish_configuration) { this.send('finish_configuration'); this.state = 'play' }
      return
    }
    if (id === s.chunk_batch_finished) { const f = Buffer.alloc(4); f.writeFloatBE(64); return this.send('chunk_batch_received', f) }
    if (id === s.kick_disconnect) return console.log('KICK', this.i, b.toString().slice(0, 200))
    if (id === s.position) {
      pos = 0; const tp = readVar(b); const flags = b.readUInt32BE(pos + 56)
      const p = [0, 8, 16].map((o, k) => b.readDoubleBE(pos + o) + ((flags >> k) & 1 && this.home ? this.home[k] : 0))
      this.send('teleport_confirm', varint(tp))
      if (!this.home) { this.send('player_loaded'); console.log('JOINED', this.i) } else if (moving) corrections++
      this.home = p; this.t = 0
    }
  }

  move () { // 초당 5.6블록으로 반지름 20의 원을 그립니다.
    if (!this.home || this.state !== 'play') return
    const a = ++this.t * 0.28 / 20; const o = Buffer.alloc(25)
    o.writeDoubleBE(this.home[0] + Math.cos(a) * 20 - 20, 0); o.writeDoubleBE(this.home[1], 8); o.writeDoubleBE(this.home[2] + Math.sin(a) * 20, 16)
    this.send('position', o)
  }
}
let corrections = 0
setInterval(() => { if (moving) for (const b of bots) b.move() }, 50)
require('readline').createInterface({ input: process.stdin }).on('line', l => {
  const [c, n] = l.split(' ')
  if (c === 'join') { const from = bots.length; for (let i = from; i < Number(n); i++) setTimeout(() => bots.push(new Bot(i)), (i - from) * 100) }
  if (c === 'move') moving = true
  if (c === 'stop') moving = false
  if (c === 'stat') { console.log(`STAT ${n} online=${bots.filter(b => b.home).length} packets=${packets} MB=${(bytes / 1e6).toFixed(1)} corrections=${corrections}`); bytes = packets = corrections = 0 }
  if (c === 'quit') process.exit(0)
})
