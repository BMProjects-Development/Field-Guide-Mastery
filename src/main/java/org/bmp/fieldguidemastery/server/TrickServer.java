package org.bmp.fieldguidemastery.server;

import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.game.*;
import org.bmp.fieldguidemastery.network.*;
import java.util.*;

public final class TrickServer {
    private record Challenge(UUID id, UUID host, String name, TrickRun.Mode mode, int score, EntryView medal, long expires) {}
    private record Session(UUID screen, UUID id, TrickRun.Mode mode, EntryView medal, Challenge challenge, long started) {}
    private record Result(UUID screen, TrickRun.Mode mode, TrickRecords.Best best, EntryView medal) {}
    private static final Map<UUID,Session> RUNS=new HashMap<>();
    private static final Map<UUID,Result> LAST=new HashMap<>();
    private static final Map<UUID,Challenge> CHALLENGES=new HashMap<>();
    private static final Set<UUID> ANSWERED=new HashSet<>();
    private static final Map<UUID,Long> REQUESTS=new HashMap<>(), INVITES=new HashMap<>();
    private static TrickRecords records;
    private static MinecraftServer server;
    private static long tick;
    public static void start(MinecraftServer value) {
        stop(); server=value; records=new TrickRecords(value.getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery/trick-records.json"));
    }
    public static void stop() {
        if(records!=null) records.save(); records=null; server=null; tick=0;
        RUNS.clear(); LAST.clear(); CHALLENGES.clear(); ANSWERED.clear(); REQUESTS.clear(); INVITES.clear();
    }
    public static void tick() {
        if(records==null) return; tick++;
        CHALLENGES.values().removeIf(c->c.expires()<tick);
        ANSWERED.removeIf(id->CHALLENGES.values().stream().noneMatch(c->c.id().equals(id)));
        RUNS.values().removeIf(s->System.nanoTime()-s.started()>120_000_000_000L);
        if(tick%200==0) records.save();
    }
    public static void leave(ServerPlayer p) {
        UUID id=p.getUUID(); RUNS.remove(id); LAST.remove(id); CHALLENGES.remove(id); REQUESTS.remove(id); INVITES.remove(id);
        CHALLENGES.values().removeIf(c->c.host().equals(id));
    }
    /** Clickable invitations carry an opaque identity, and are usable only by the intended recipient. */
    public static void open(ServerPlayer p, UUID id) {
        if(records==null || !p.connection.hasChannel(TrickState.TYPE)) return;
        Challenge c=CHALLENGES.get(p.getUUID());
        if(c==null || !c.id().equals(id) || c.expires()<tick) { p.displayClientMessage(Component.translatable("mastery.tricks.expired"),false); return; }
        state(p,TrickState.Phase.LOBBY,true,UUID.randomUUID(),CoinAction.NONE,c.mode(),c.medal(),c,null,false,"");
    }
    public static void action(ServerPlayer p, TrickAction a) {
        if(records==null || !p.connection.hasChannel(TrickState.TYPE)) return;
        UUID id=p.getUUID();
        if(a.action()==TrickAction.Action.CANCEL) {
            Session s=RUNS.get(id); if(s!=null && s.screen().equals(a.screen())) RUNS.remove(id); return;
        }
        long now=System.nanoTime();
        if(a.action()==TrickAction.Action.FINISH) { finish(p,a,now); return; }
        Challenge c=CHALLENGES.get(id);
        if(c!=null && c.expires()<tick) c=null;
        // The received medal remains a playable skin for the invitation's lifetime, including other modes.
        EntryView medal=c!=null && c.medal().id().equals(a.medal())?c.medal():MasteryServer.earnedMedal(p,ResourceLocation.tryParse(a.medal()));
        if(c!=null && (!c.id().equals(a.target()) || c.mode()!=a.mode())) c=null;
        if(medal==null) { state(p,TrickState.Phase.LOBBY,false,a.screen(),CoinAction.NONE,a.mode(),null,null,null,false,"mastery.tricks.invalid"); return; }
        if(now-REQUESTS.getOrDefault(id,Long.MIN_VALUE/2)<100_000_000L) {
            state(p,TrickState.Phase.LOBBY,false,a.screen(),CoinAction.NONE,a.mode(),medal,c,null,false,"mastery.tricks.slow_down"); return;
        }
        REQUESTS.put(id,now);
        switch(a.action()) {
            case OPEN -> state(p,TrickState.Phase.LOBBY,false,a.screen(),CoinAction.NONE,a.mode(),medal,c,null,false,records.writable()?"":"mastery.tricks.unavailable");
            case START -> {
                if(!records.writable()) { state(p,TrickState.Phase.LOBBY,false,a.screen(),CoinAction.NONE,a.mode(),medal,c,null,false,"mastery.tricks.unavailable"); return; }
                Session s=new Session(a.screen(),UUID.randomUUID(),a.mode(),medal,c,now); RUNS.put(id,s);
                state(p,TrickState.Phase.READY,false,s.screen(),s.id(),s.mode(),medal,c,null,false,"");
            }
            case STYLE -> {
                records.select(id,a.cosmetic());
                Result last=LAST.get(id);
                boolean result=last!=null && last.screen().equals(a.screen()) && last.mode()==a.mode();
                state(p,result?TrickState.Phase.RESULT:TrickState.Phase.LOBBY,false,a.screen(),CoinAction.NONE,a.mode(),medal,c,
                        result?last.best():null,false,records.save()?"":"mastery.tricks.save_retry");
            }
            case INVITE -> invite(p,a);
            default -> {}
        }
    }
    private static void finish(ServerPlayer p, TrickAction a, long now) {
        Session s=RUNS.get(p.getUUID());
        if(s==null || !s.id().equals(a.target()) || !s.screen().equals(a.screen())) return;
        RUNS.remove(p.getUUID());
        try {
            TrickRun replay=TrickRun.replay(s.mode(),a.replay());
            // Wall time is independent of server TPS. Tolerance covers frame and packet scheduling.
            if(replay.ticks()/(double)TrickRun.HZ > (now-s.started())/1e9+.25) throw new IllegalArgumentException("Accelerated replay");
            if((now-s.started())/1e9 > replay.ticks()/(double)TrickRun.HZ+5) throw new IllegalArgumentException("Stale replay");
            int unlocked=records.unlockedCount(p.getUUID()); boolean improved=records.record(p.getUUID(),replay);
            boolean saved=records.save();
            LAST.put(p.getUUID(),new Result(s.screen(),s.mode(),new TrickRecords.Best(replay.score(),replay.bestCombo(),replay.perfects()),s.medal()));
            String notice=records.unlockedCount(p.getUUID())>unlocked?"mastery.tricks.unlocked":"";
            if(s.challenge()!=null) {
                boolean met=replay.score()>=s.challenge().score();
                notice=met?"mastery.tricks.challenge_met":"mastery.tricks.challenge_retry";
                ServerPlayer host=server.getPlayerList().getPlayer(s.challenge().host());
                if(met && host!=null && ANSWERED.add(s.challenge().id())) {
                    host.displayClientMessage(Component.translatable("mastery.tricks.challenge_reply",p.getDisplayName(),
                            Component.translatable("mastery.tricks.mode."+s.mode().name().toLowerCase(Locale.ROOT)),TrickRun.format(s.mode(),replay.score())),false);
                }
            }
            if(!saved) notice="mastery.tricks.save_retry";
            state(p,TrickState.Phase.RESULT,false,s.screen(),s.id(),s.mode(),s.medal(),s.challenge(),
                    new TrickRecords.Best(replay.score(),replay.bestCombo(),replay.perfects()),improved,notice);
        } catch(IllegalArgumentException | IllegalStateException e) {
            state(p,TrickState.Phase.LOBBY,false,s.screen(),CoinAction.NONE,s.mode(),s.medal(),s.challenge(),null,false,"mastery.tricks.invalid");
        }
    }
    private static void invite(ServerPlayer p, TrickAction a) {
        Result r=LAST.get(p.getUUID()); ServerPlayer guest=server.getPlayerList().getPlayer(a.target());
        String notice="mastery.tricks.invalid";
        if(r!=null && r.best().score()>0 && guest!=null && guest!=p && guest.connection.hasChannel(TrickState.TYPE)) {
            if(tick-INVITES.getOrDefault(p.getUUID(),-100L)<100) notice="mastery.tricks.cooldown";
            else {
                Challenge c=new Challenge(UUID.randomUUID(),p.getUUID(),p.getGameProfile().getName(),r.mode(),r.best().score(),r.medal(),tick+6000);
                CHALLENGES.put(guest.getUUID(),c); INVITES.put(p.getUUID(),tick); notice="mastery.tricks.sent";
                guest.displayClientMessage(Component.literal("◆ ").append(Component.translatable("mastery.tricks.invitation",p.getDisplayName(),
                                Component.translatable("mastery.tricks.mode."+r.mode().name().toLowerCase(Locale.ROOT)),TrickRun.format(r.mode(),r.best().score())))
                        .append(" ").append(Component.translatable("mastery.tricks.accept").withStyle(style->style.withUnderlined(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/mastery tricks "+c.id())))),false);
            }
        }
        if(r!=null) state(p,TrickState.Phase.RESULT,false,a.screen(),CoinAction.NONE,r.mode(),r.medal(),null,r.best(),false,notice);
        else p.displayClientMessage(Component.translatable(notice),false);
    }
    private static void state(ServerPlayer p, TrickState.Phase phase, boolean open, UUID screen, UUID run, TrickRun.Mode mode,
                              EntryView medal, Challenge challenge, TrickRecords.Best result, boolean newBest, String notice) {
        List<TrickState.Player> players=server.getPlayerList().getPlayers().stream().filter(other->other!=p && other.connection.hasChannel(TrickState.TYPE))
                .sorted(Comparator.comparing(other->other.getGameProfile().getName())).limit(64)
                .map(other->new TrickState.Player(other.getUUID(),other.getGameProfile().getName())).toList();
        UUID id=p.getUUID();
        PacketDistributor.sendToPlayer(p,new TrickState(phase,open,screen,run,mode,medal,records.bests(id),records.cosmetic(id),records.unlocked(id),records.learned(id),
                result,newBest,notice,players,challenge==null?CoinAction.NONE:challenge.id(),challenge==null?"":challenge.name(),challenge==null?0:challenge.score()));
    }
    private TrickServer() {}
}
