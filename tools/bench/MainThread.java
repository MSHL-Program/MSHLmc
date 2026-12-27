import jdk.jfr.consumer.*; import java.nio.file.*; import java.util.*;
/** JFR 기록에서 메인 스레드의 표본을 작업별로 나눕니다. 한 표본은 스택 안쪽부터 가장 먼저 만나는 항목 하나에만 들어갑니다. 사용법: java MainThread.java 기록.jfr */
public class MainThread { static final String[][] C = {
 {"엔티티 추적: 누가 보는지 계산","TrackedEntity.updatePlayer","TrackedEntity.moonrise$tick","TrackedEntity.updatePlayers"},
 {"엔티티 추적: 바뀐 값 보내기","ServerEntity.sendChanges","TrackedEntity.sendToTrackingPlayers","TrackedEntity.broadcast","ServerEntity.sendDirtyEntityData","ServerEntity.sendPairingData","ServerEntity.addPairing"},
 {"엔티티 추적: 나머지","ChunkMap.newTrackerTick"},
 {"몹 목표 찾기·시야 확인","NearestAttackableTargetGoal.findTarget","Sensing.hasLineOfSight","Sensor.tick","TargetingConditions.test","LivingEntity.hasLineOfSight","TargetGoal.canContinueToUse","TargetGoal.canAttack","HurtByTargetGoal.canUse"},
 {"길 찾기","PathFinder.findPath","PathNavigation.createPath","PathNavigation.recomputePath"},
 {"청크 패킷 만들기·보내기","ClientboundLevelChunkWithLightPacket.<init>","PlayerChunkSender.sendChunk","RegionizedPlayerChunkLoader.tick"},
 {"폭발: 피해·범위 계산","ServerExplosion.getSeenPercent","ServerExplosion.calculateExplodedPositions","ServerExplosion.hurtEntities"},
 {"폭발: 나머지","ServerExplosion.explode","ServerLevel.explode"},
 {"위치 표시줄","ServerWaypointManager.mshl$flushUpdates"},
 {"공격 처리","ServerGamePacketListenerImpl.handleInteract","Player.attack"},
 {"플레이어 이동 패킷 처리","ServerGamePacketListenerImpl.handleMovePlayer"},
 {"자연 몹 생성","NaturalSpawner.spawnForChunk","ServerChunkCache.tickSpawningChunk","NaturalSpawner.createState"},
 {"블록 랜덤 틱","ServerLevel.tickChunk","ServerLevel.optimiseRandomTick"},
 {"엔티티끼리 밀기","LivingEntity.pushEntities"},
 {"엔티티 이동·충돌","Entity.move","LivingEntity.travel"},
 {"활성 범위 검사","ActivationRange.activateEntities"},
 {"인벤토리·발전 과제 확인","AbstractContainerMenu.broadcastChanges"},
 {"플레이어 틱의 나머지","ServerPlayer.doTick","ServerPlayer.tick","ServerGamePacketListenerImpl.tick"},
 {"몹 틱의 나머지","ServerLevel.tickNonPassenger"},
 {"측정 도구 자신","BenchPlugin.*","CraftScheduler.mainThreadHeartbeat"},
 {"연결 처리","MinecraftServer.tickConnection"},
 {"청크 관리","ServerChunkCache.tick"}};
 public static void main(String[] a) throws Exception { Map<String,Integer> m=new HashMap<>(); int n=0, all=0; Map<String,Integer> rest=new HashMap<>();
  try(RecordingFile f=new RecordingFile(Path.of(a[0]))){ while(f.hasMoreEvents()){ var e=f.readEvent(); if(!e.getEventType().getName().equals("jdk.ExecutionSample")) continue; var t=e.getThread("sampledThread"); if(t==null||!"Server thread".equals(t.getJavaName())||e.getStackTrace()==null) continue; all++;
   List<String> s=new ArrayList<>(); for(var x:e.getStackTrace().getFrames()) if(x.isJavaFrame()) s.add(x.getMethod().getType().getName().replaceAll(".*[.$](?=TrackedEntity)","").replaceAll(".*\\.","")+"."+x.getMethod().getName());
   n++; String hit=null; for(String fr:s){ for(String[] c:C){ for(int i=1;i<c.length;i++) if(fr.equals(c[i])||c[i].endsWith("*")&&fr.startsWith(c[i].substring(0,c[i].length()-1))){hit=c[0];break;} if(hit!=null)break;} if(hit!=null)break; }
   if(hit==null){hit="그 밖"; for(int i=s.size()-1;i>=0;i--) if(s.get(i).matches("(ServerLevel|MinecraftServer|PacketUtils|PacketProcessor|BlockableEventLoop|ServerChunkCache).*")) { rest.merge(s.get(Math.max(0,i-1)),1,Integer::sum); break; } } m.merge(hit,1,Integer::sum); } }
  final int N=n; System.out.println("표본 "+N); m.entrySet().stream().sorted((x,y)->y.getValue()-x.getValue()).forEach(x->System.out.printf("%5.1f%%  %s%n",100.0*x.getValue()/N,x.getKey())); } }
