// 플레이어로 접속해 플러그인을 실제로 써 봅니다. 사용법: node play.js 포트 first|second
const mineflayer = require('mineflayer')
const { Vec3 } = require('vec3')
const [port, phase] = [Number(process.argv[2]), process.argv[3]]
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const X = 1000; const Y = 200; const Z = 1000 // 공중에 만든 시험용 바닥
let failed = 0

function join (name) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({ host: '127.0.0.1', port, username: name, auth: 'offline', version: process.env.MC || '1.21.11' })
    bot.log = []
    bot.on('message', (m, where) => bot.log.push(m.toString()))
    bot._client.on('action_bar', p => bot.log.push('BAR ' + JSON.stringify(p)))
    bot.on('kicked', r => { console.log('KICKED', name, JSON.stringify(r)); reject(new Error('kicked')) })
    bot.on('error', e => console.log('BOTERROR', name, e.message))
    bot.once('spawn', () => resolve(bot))
  })
}
// 명령을 보내고 원하는 답이 올 때까지 기다립니다.
async function ask (bot, text, want, ms = 6000) {
  const from = bot.log.length
  bot.chat(text)
  for (let t = 0; t < ms; t += 50) { await sleep(50); if (bot.log.slice(from).some(m => want.test(m))) return true }
  return 'got: ' + bot.log.slice(from).join(' | ').slice(0, 300)
}
async function until (f, ms = 6000) { for (let t = 0; t < ms; t += 50) { if (await f()) return true; await sleep(50) } return false }
async function check (plugin, what, f) {
  let r; try { r = await f() } catch (e) { r = e.message }
  if (r !== true) failed++
  console.log(`${r === true ? 'PASS' : 'FAIL'} ${plugin}: ${what}${r === true ? '' : ' -> ' + r}`)
}
const near = (bot, x, y, z, d = 2) => bot.entity.position.distanceTo(new Vec3(x, y, z)) < d
const at = (dx, dy, dz) => new Vec3(X + dx, Y + dy, Z + dz)
const name = (bot, p) => bot.blockAt(p)?.name
const server = (bot, p, type, world = 'world') => ask(bot, `/probe block ${world} ${p.x} ${p.y} ${p.z}`, new RegExp('^BLOCK ' + type + '$'))
const tryDig = async (bot, p) => { await bot.lookAt(p.offset(0.5, 0.5, 0.5), true); await Promise.race([bot.dig(bot.blockAt(p), true).catch(() => {}), sleep(3000)]); await sleep(400) }

async function first () {
  const admin = await join('Admin'); const user = await join('User')
  await sleep(1500)
  await check('WorldEdit', '영역 채우기(//set)', async () => {
    await ask(admin, `/minecraft:tp Admin ${X} ${Y + 5} ${Z}`, /Teleported/)
    await sleep(2500)
    await ask(admin, `//pos1 ${X - 12},${Y},${Z - 12}`, /position set/i); await ask(admin, `//pos2 ${X + 12},${Y},${Z + 12}`, /position set/i)
    const r = await ask(admin, '//set stone', /625 blocks|Operation completed/i); if (r !== true) return r
    return server(admin, at(5, 0, 5), 'STONE')
  })
  await check('WorldEdit', '되돌리기(//undo)와 다시 하기(//redo)', async () => {
    let r = await ask(admin, '//undo', /Undid/i); if (r !== true) return r
    r = await server(admin, at(5, 0, 5), 'AIR'); if (r !== true) return r
    r = await ask(admin, '//redo', /Redid/i); if (r !== true) return r
    return server(admin, at(5, 0, 5), 'STONE')
  })
  await check('WorldEdit', '복사해서 붙이기(//copy, //paste)', async () => {
    await ask(admin, `/minecraft:tp Admin ${X} ${Y + 1} ${Z}`, /Teleported/); await sleep(500)
    await ask(admin, '//copy', /copied/i)
    admin.physicsEnabled = false // 붙이기 전에 봇이 떨어지면 한 칸 아래에 붙습니다. Paper에서도 같습니다.
    await ask(admin, `/minecraft:tp Admin ${X} ${Y + 21} ${Z}`, /Teleported/)
    const r = await ask(admin, '//paste', /pasted/i); admin.physicsEnabled = true; if (r !== true) return r
    const p = await server(admin, at(5, 20, 5), 'STONE'); await ask(admin, '//undo', /Undid/i); return p
  })
  for (const b of ['Admin', 'User']) await ask(admin, `/minecraft:tp ${b} ${X} ${Y + 1} ${Z}`, /Teleported/)
  await until(() => name(user, at(1, 0, 0)) === 'stone')
  await ask(admin, '/minecraft:gamemode survival User', /game mode/i); await ask(admin, '/minecraft:give User minecraft:diamond_pickaxe', /Gave/)
  await ask(admin, '/minecraft:give User minecraft:dirt 16', /Gave/)
  await sleep(800)

  await check('EssentialsX', '집 정하고 돌아오기(/sethome, /home)', async () => {
    let r = await ask(user, '/sethome base', /home set/i); if (r !== true) return r
    await ask(admin, `/minecraft:tp User ${X + 9} ${Y + 1} ${Z + 9}`, /Teleported/); await until(() => near(user, X + 9, Y + 1, Z + 9))
    r = await ask(user, '/home base', /teleporting/i); if (r !== true) return r
    return await until(() => near(user, X, Y + 1, Z)) || 'position ' + user.entity.position
  })
  await check('EssentialsX', '순간이동 요청과 수락(/tpa, /tpaccept)', async () => {
    await ask(admin, `/minecraft:tp Admin ${X - 9} ${Y + 1} ${Z - 9}`, /Teleported/)
    let r = await ask(user, '/tpa Admin', /request sent/i); if (r !== true) return r
    r = await ask(admin, '/tpaccept', /accepted/i); if (r !== true) return r
    return await until(() => near(user, X - 9, Y + 1, Z - 9)) || 'position ' + user.entity.position
  })
  await check('EssentialsX', '돈 주고받기(/eco, /pay, /balance)', async () => {
    let r = await ask(admin, '/eco set User 100', /100/); if (r !== true) return r
    r = await ask(user, '/pay Admin 30', /30/); if (r !== true) return r
    return ask(user, '/balance', /\$70(\D|$)/)
  })
  await check('EssentialsX', '귓속말(/msg)', async () => { const n = user.log.length; admin.chat('/msg User secret77'); return await until(() => user.log.slice(n).some(m => m.includes('secret77'))) })
  await check('EssentialsX', '워프(/setwarp, /warp)', async () => {
    await ask(admin, `/minecraft:tp Admin ${X + 6} ${Y + 1} ${Z}`, /Teleported/); await sleep(500)
    let r = await ask(admin, '/setwarp shop', /set/i); if (r !== true) return r
    r = await ask(admin, '/warp shop User', /warp/i); if (r !== true) return r
    return await until(() => near(user, X + 6, Y + 1, Z)) || 'position ' + user.entity.position
  })
  await check('Vault', '돈·권한 플러그인 연결', () => ask(user, '/probe vault', /VAULT .*Essentials.* \+7\.5 LuckPerms default/))
  await check('LuckPerms', '권한 주기 전에는 없음', () => ask(user, '/probe perm', /^PERM false$/))
  await check('LuckPerms', '그룹 권한이 접속 중에 바로 적용', async () => {
    admin.chat('/lp creategroup vip'); await sleep(700); admin.chat('/lp group vip permission set probe.vip true'); await sleep(700)
    admin.chat('/lp group vip parent add default'); await sleep(700); admin.chat('/lp user User parent set vip'); await sleep(1500)
    return ask(user, '/probe perm', /^PERM true$/)
  })
  await check('PlaceholderAPI', '변수 바꾸기', () => ask(user, '/probe papi', /^PAPI hello:User$/))
  await check('ProtocolLib', '보내는 패킷 내용 바꾸기', () => ask(user, '/probe bar', /CHANGED_BY_PROTOCOLLIB/))
  await check('Bukkit API', '상자 메뉴 클릭 막기', async () => {
    const n = user.log.length; const open = new Promise(resolve => user.once('windowOpen', resolve))
    user.chat('/probe menu'); await Promise.race([open, sleep(5000)]); await sleep(300)
    user.clickWindow(3, 0, 0).catch(() => {})
    const ok = await until(() => user.log.slice(n).includes('MENU_CLICK 3 DIAMOND')); user.closeWindow(user.currentWindow || user.inventory); await sleep(300)
    return ok && user.inventory.items().every(i => i.name !== 'diamond')
  })
  await check('Bukkit API', '비동기 작업에서 메인으로 돌아오기', () => ask(user, '/probe async', /^ASYNC true true$/))

  // 보호 구역은 x가 음수인 쪽입니다.
  await check('WorldGuard', '구역 만들기(/rg define)', async () => {
    await ask(admin, `//pos1 ${X - 12},${Y - 2},${Z - 12}`, /position set/i); await ask(admin, `//pos2 ${X - 1},${Y + 6},${Z + 12}`, /position set/i)
    return ask(admin, '/rg define safe', /new region has been made named 'safe'/i)
  })
  await check('WorldGuard', '구역 안에서 일반 플레이어가 블록을 캐지 못함', async () => {
    await ask(admin, `/minecraft:tp User ${X - 5} ${Y + 1} ${Z}`, /Teleported/); await sleep(1000)
    await user.equip(user.inventory.items().find(i => i.name === 'diamond_pickaxe'), 'hand')
    await tryDig(user, at(-6, 0, 0)); return server(admin, at(-6, 0, 0), 'STONE')
  })
  await check('WorldGuard', '구역 안에서 일반 플레이어가 블록을 놓지 못함', async () => {
    await user.equip(user.inventory.items().find(i => i.name === 'dirt'), 'hand')
    await Promise.race([user.placeBlock(user.blockAt(at(-7, 0, 1)), new Vec3(0, 1, 0)).catch(() => {}), sleep(2500)])
    return server(admin, at(-7, 1, 1), 'AIR')
  })
  await check('WorldGuard', '구역 주인으로 추가하면 캘 수 있음', async () => {
    await ask(admin, '/rg addmember safe User', /safe/i); await sleep(1500)
    await user.equip(user.inventory.items().find(i => i.name === 'diamond_pickaxe'), 'hand')
    await tryDig(user, at(-6, 0, 0)); return server(admin, at(-6, 0, 0), 'AIR')
  })
  await check('CoreProtect', '구역 밖에서 캐고 놓은 기록이 남음(/co inspect)', async () => {
    await ask(admin, `/minecraft:tp User ${X + 5} ${Y + 1} ${Z}`, /Teleported/); await sleep(1000)
    await tryDig(user, at(6, 0, 0)); let r = await server(admin, at(6, 0, 0), 'AIR'); if (r !== true) return 'dig ' + r
    await user.equip(user.inventory.items().find(i => i.name === 'dirt'), 'hand')
    await Promise.race([user.placeBlock(user.blockAt(at(7, 0, 1)), new Vec3(0, 1, 0)).catch(() => {}), sleep(3000)])
    r = await server(admin, at(7, 1, 1), 'DIRT'); if (r !== true) return 'place ' + r
    // 기록은 조금 늦게 저장됩니다. 놓은 기록까지 저장된 뒤에 다음 시험에서 되돌립니다.
    for (let i = 0; i < 8; i++) { await sleep(2000); r = await ask(admin, '/co lookup u:User t:1h a:block', /placed dirt/i, 2000); if (r === true) break }
    return r
  })
  await check('CoreProtect', '되돌리기(/co rollback)', async () => {
    await ask(admin, `/minecraft:tp Admin ${X + 4} ${Y + 1} ${Z}`, /Teleported/); await sleep(1500)
    const r = await ask(admin, '/co rollback u:User t:1h r:20', /Rollback completed/i, 15000); if (r !== true) return r
    await sleep(500); const a = await server(admin, at(6, 0, 0), 'STONE'); return a === true ? server(admin, at(7, 1, 1), 'AIR') : a
  })
  await check('Multiverse-Core', '월드 만들기(/mv create)', () => ask(admin, '/mv create mvtest normal --world-type flat', /(world|complete).*(created|complete)/i, 60000))
  await check('Multiverse-Core', '다른 월드로 갔다 오기(/mv tp)', async () => {
    const n = user.log.length; admin.chat('/mv tp User mvtest'); let moved = false
    const h = () => { moved = true }; user.on('respawn', h)
    if (!await until(() => moved, 15000)) return 'no respawn ' + admin.log.slice(-3).join(' | ')
    await until(() => user.blockAt(user.entity.position.offset(0, -1, 0)), 10000); await sleep(1000)
    const r = await ask(admin, '/minecraft:execute as User at @s if dimension minecraft:mvtest', /passed/i); if (r !== true) return r
    moved = false; user.chat('/home base'); return await until(() => moved && near(user, X, Y + 1, Z), 15000) || 'home ' + user.entity.position
  })
  await check('기본 기능', '죽고 다시 살아나기', async () => {
    let back = false; user.once('death', () => user.once('spawn', () => { back = true })); await ask(admin, '/minecraft:gamerule keep_inventory true', /./)
    admin.chat('/minecraft:kill User'); return await until(() => back && user.health > 0, 15000)
  })
  await check('기본 기능', '죽은 뒤에도 아이템 유지(keepInventory)', async () => await until(() => user.inventory.items().some(i => i.name === 'diamond_pickaxe')))
  user.chat('/home base'); await until(() => near(user, X, Y + 1, Z), 8000)
  await finish(admin, user)
}

async function second () { // 서버를 껐다 켠 뒤
  const admin = await join('Admin'); const user = await join('User'); await sleep(2500)
  await check('다시 켠 뒤', '위치 유지', async () => await until(() => near(user, X, Y + 1, Z, 4)) || 'position ' + user.entity.position)
  await check('다시 켠 뒤', '아이템 유지', async () => user.inventory.items().some(i => i.name === 'diamond_pickaxe') && user.inventory.items().some(i => i.name === 'dirt'))
  await check('다시 켠 뒤', 'LuckPerms 권한 유지', () => ask(user, '/probe perm', /^PERM true$/))
  await check('다시 켠 뒤', 'EssentialsX 돈 유지', () => ask(user, '/balance', /\$77\.50?/))
  await check('다시 켠 뒤', 'EssentialsX 집 유지', () => ask(user, '/home base', /teleporting/i))
  await check('다시 켠 뒤', 'WorldGuard 구역 유지', () => ask(admin, '/rg info safe', /safe/i))
  await check('다시 켠 뒤', 'Multiverse-Core 월드 유지', () => ask(admin, '/mv list', /mvtest/i))
  await check('다시 켠 뒤', 'CoreProtect 기록 유지', () => ask(admin, '/co lookup u:User t:1h a:block', /broke|placed/i, 9000))
  await check('다시 켠 뒤', 'WorldEdit로 고친 블록 유지', () => server(admin, at(5, 0, 5), 'STONE'))
  await finish(admin, user)
}
async function finish (admin, user) { admin.chat('/probe report'); await sleep(500); console.log(`DONE failed=${failed}`); user.quit(); admin.quit(); setTimeout(() => process.exit(0), 700) }
process.on('unhandledRejection', e => console.log('UNHANDLED', e.message))
;(phase === 'second' ? second : first)().catch(e => { console.log('FAIL', e.stack); process.exit(1) })
