// 측정용 봇입니다. 물리 계산 없이 이동 패킷만 보냅니다.
// MC=26.1처럼 다른 버전으로 접속할 수 있습니다(기본 1.21.11).
// 사용법: node bots.js 포트 봇수   (표준 입력으로 roam, farm, farms, factory, explore, quit을 받습니다)
const mc = require('minecraft-protocol')
const [port, count] = process.argv.slice(2).map(Number)
let scene = 'idle'
let chunks = 0
const bots = []

function join (i) {
  const client = mc.createClient({ host: '127.0.0.1', port, username: 'Bot' + String(i).padStart(2, '0'), version: process.env.MC || '1.21.11', auth: 'offline' })
  const bot = { client, pos: null, home: null, t: 0, chunks: new Set() }
  client.on('position', p => {
    const f = p.flags || {}
    const o = bot.pos || { x: 0, y: 0, z: 0 }
    bot.pos = { x: p.x + (f.x ? o.x : 0), y: p.y + (f.y ? o.y : 0), z: p.z + (f.z ? o.z : 0) }
    client.write('teleport_confirm', { teleportId: p.teleportId })
    // 서버가 위치를 되돌리면 실제 클라이언트처럼 그 위치에서 다시 출발합니다.
    bot.home = { ...bot.pos }; bot.t = 0
    if (!bot.ready) { bot.ready = true; client.write('player_loaded', {}); console.log('JOINED', i) }
  })
  client.on('chunk_batch_finished', () => client.write('chunk_batch_received', { chunksPerTick: 64 }))
  client.on('map_chunk', p => { chunks++; bot.chunks.add(p.x + ',' + p.z) })
  client.on('respawn', () => bot.chunks.clear())
  client.on('unload_chunk', p => bot.chunks.delete(p.chunkX + ',' + p.chunkZ))
  client.on('kick_disconnect', p => console.log('KICK', i, JSON.stringify(p)))
  client.on('disconnect', p => console.log('KICK', i, JSON.stringify(p)))
  client.on('error', e => console.log('ERROR', i, e.message))
  client.on('end', r => { bot.pos = null; console.log('END', i, r) })
  bots.push(bot)
}

for (let i = 0; i < count; i++) setTimeout(join, i * 250, i)

setInterval(() => {
  for (const b of bots) {
    if (!b.pos || b.client.state !== 'play' || scene === 'idle') continue
    b.t++
    let { x, y, z } = b.home
    if (scene === 'explore') { // 바깥쪽으로 초당 20블록
      const d = Math.hypot(x, z) || 1
      x += x / d * b.t; z += z / d * b.t
    } else { // 초당 5.6블록으로 원을 그리며 이동
      const r = /farm|factory/.test(scene) ? 6 : 40
      const a = b.t * 0.28 / r
      x += Math.cos(a) * r - r; z += Math.sin(a) * r
    }
    // 아직 받지 못한 청크로는 들어가지 않고 기다립니다.
    if (!b.chunks.has(Math.floor(x / 16) + ',' + Math.floor(z / 16))) { b.t--; continue }
    b.pos = { x, y, z }
    b.client.write('position', { x, y, z, flags: { onGround: false, hasHorizontalCollision: false } })
  }
}, 50)

require('readline').createInterface({ input: process.stdin }).on('line', l => {
  if (l === 'quit') process.exit(0)
  if (l === 'chunks') { console.log('CHUNKS', chunks); chunks = 0; return }
  scene = l
  for (const b of bots) if (b.pos) { b.home = { ...b.pos }; b.t = 0 }
})
