package org.bmp.fieldguidemastery.server;

import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.game.*;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.TrophyTier;
import java.util.*;
import java.security.SecureRandom;

public final class CoinServer {
    private record Details(EntryView medal, String host, String guest) {}
    private static CoinMatches matches = new CoinMatches();
    private static CoinScoreStore scores;
    private static MinecraftServer server;
    private static final Map<UUID, Details> DETAILS = new HashMap<>();
    private static final Map<UUID, Long> REQUESTS = new HashMap<>(), INVITES = new HashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static long tick;
    public static void start(MinecraftServer value) {
        stop(); server=value; scores=new CoinScoreStore(value.getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery/coin-scores.json"));
    }
    public static void stop() {
        if(scores!=null) {
            for(var m:matches.landed(Long.MAX_VALUE)) finish(m);
            scores.save();
        }
        scores=null; server=null; matches=new CoinMatches(); DETAILS.clear(); REQUESTS.clear(); INVITES.clear(); tick=0;
    }
    public static void tick() {
        if(scores==null) return;
        tick++;
        for(var m:matches.expired(tick)) ended(m,"mastery.coin.expired");
        for(var m:matches.landed(tick)) finish(m);
        if(tick%200==0) scores.save();
    }
    public static void leave(ServerPlayer p) {
        var m=matches.current(p.getUUID());
        if(m!=null && matches.cancel(p.getUUID(),m.id())!=null) ended(m,"mastery.coin.cancelled");
        REQUESTS.remove(p.getUUID()); INVITES.remove(p.getUUID());
    }
    public static void open(ServerPlayer p) { action(p,new CoinAction(CoinAction.Action.OPEN,CoinAction.NONE,"",true)); }
    public static void action(ServerPlayer p,CoinAction a) {
        if(scores==null || !p.connection.hasChannel(CoinState.TYPE)) return;
        UUID id=p.getUUID();
        if(a.action()!=CoinAction.Action.CANCEL) {
            if(tick-REQUESTS.getOrDefault(id,-100L)<4) return;
            REQUESTS.put(id,tick);
        }
        if(a.action()==CoinAction.Action.OPEN || a.action()==CoinAction.Action.REFRESH) {
            state(p,matches.current(id),a.action()==CoinAction.Action.OPEN,""); return;
        }
        if(a.action()==CoinAction.Action.INVITE) {
            if(!scores.writable()) { state(p,matches.current(id),false,"mastery.coin.unavailable"); return; }
            ServerPlayer guest=server.getPlayerList().getPlayer(a.target());
            EntryView medal=MasteryServer.earnedMedal(p,ResourceLocation.tryParse(a.medal()));
            if(guest==null || guest.equals(p) || !guest.connection.hasChannel(CoinState.TYPE) || medal==null) {
                state(p,matches.current(id),false,"mastery.coin.invalid"); return;
            }
            if(tick-INVITES.getOrDefault(id,-100L)<100) { state(p,matches.current(id),false,"mastery.coin.cooldown"); return; }
            var m=matches.invite(id,guest.getUUID(),medal.id(),a.heads(),tick);
            if(m==null) { state(p,matches.current(id),false,"mastery.coin.busy"); return; }
            DETAILS.put(m.id(),new Details(medal,p.getGameProfile().getName(),guest.getGameProfile().getName()));
            INVITES.put(id,tick); state(p,m,false,""); state(guest,m,false,"");
            message(guest,Component.translatable("mastery.coin.invitation",p.getDisplayName(),Component.translatable(medal.nameKey())),medal.tier());
        } else if(a.action()==CoinAction.Action.ACCEPT) {
            var pending=matches.current(id);
            if(pending==null || server.getPlayerList().getPlayer(pending.host())==null || !scores.writable()) {
                state(p,pending,false,"mastery.coin.invalid"); return;
            }
            var m=matches.accept(id,a.target(),tick,RANDOM.nextBoolean(),RANDOM.nextLong());
            if(m==null) { state(p,pending,false,"mastery.coin.invalid"); return; }
            state(server.getPlayerList().getPlayer(m.host()),m,false,""); state(p,m,false,"");
        } else if(a.action()==CoinAction.Action.CANCEL) {
            var m=matches.cancel(id,a.target());
            if(m!=null) ended(m,"mastery.coin.cancelled");
        }
    }
    private static void ended(CoinMatches.Match m,String notice) {
        DETAILS.remove(m.id());
        for(UUID id:List.of(m.host(),m.guest())) {
            ServerPlayer p=server.getPlayerList().getPlayer(id);
            if(p!=null) state(p,null,false,notice);
        }
    }
    private static void finish(CoinMatches.Match m) {
        Details d=DETAILS.get(m.id()); if(d==null) return;
        boolean draw=m.winner()==null,hostWon=!draw && m.winner().equals(m.host());
        if(!draw) scores.record(m.winner(),hostWon?d.host():d.guest(),m.other(m.winner()),hostWon?d.guest():d.host());
        boolean saved=scores.save();
        for(UUID id:List.of(m.host(),m.guest())) {
            ServerPlayer p=server.getPlayerList().getPlayer(id); if(p==null) continue;
            var s=scores.get(id);
            send(p,new CoinState(CoinState.Phase.RESULT,false,m.id(),m.other(id),id.equals(m.host())?d.guest():d.host(),
                    d.medal(),d.host(),m.choice(id),m.resultHeads(),s.wins(),s.losses(),saved?"":"mastery.coin.save_retry",0,List.of(),leaders(),m.tossSeed()));
            if(draw) message(p,Component.translatable(m.toss().outcome()==CoinToss.Outcome.EDGE?"mastery.coin.edge_chat":"mastery.coin.fumble_chat"),d.medal().tier());
            else message(p,Component.translatable(m.winner().equals(id)?"mastery.coin.won_chat":"mastery.coin.lost_chat",
                    Component.translatable(m.resultHeads()?"mastery.coin.heads":"mastery.coin.tails"),s.wins(),s.losses()),d.medal().tier());
        }
        DETAILS.remove(m.id());
    }
    private static void state(ServerPlayer p,CoinMatches.Match m,boolean open,String notice) {
        if(p==null) return;
        var s=scores.get(p.getUUID()); Details d=m==null?null:DETAILS.get(m.id());
        CoinState.Phase phase=m==null?CoinState.Phase.LOBBY:m.started()?CoinState.Phase.FLIPPING:
                m.host().equals(p.getUUID())?CoinState.Phase.WAITING:CoinState.Phase.INVITED;
        List<CoinState.Player> players=m==null?server.getPlayerList().getPlayers().stream()
                .filter(other->!other.equals(p) && other.connection.hasChannel(CoinState.TYPE))
                .sorted(Comparator.comparing(other->other.getGameProfile().getName()))
                .limit(64).map(other->new CoinState.Player(other.getUUID(),other.getGameProfile().getName(),
                        scores.get(other.getUUID()).wins(),scores.get(other.getUUID()).losses())).toList():List.of();
        send(p,new CoinState(phase,open,m==null?CoinAction.NONE:m.id(),m==null?CoinAction.NONE:m.other(p.getUUID()),
                d==null?"":m.host().equals(p.getUUID())?d.guest():d.host(),d==null?null:d.medal(),d==null?"":d.host(),
                m!=null&&m.choice(p.getUUID()),m!=null&&m.started()&&m.resultHeads(),s.wins(),s.losses(),notice,
                m!=null&&m.started()?(int)Math.max(0,m.lands()-tick):0,players,leaders(),m==null?0:m.tossSeed()));
    }
    private static List<CoinState.Player> leaders() {
        return scores.scores().entrySet().stream().sorted(Comparator.<Map.Entry<UUID,CoinScoreStore.Score>>comparingLong(e->e.getValue().wins()).reversed()
                .thenComparingLong(e->e.getValue().losses()).thenComparing(e->e.getKey().toString())).limit(8)
                .map(e->new CoinState.Player(e.getKey(),e.getValue().name(),e.getValue().wins(),e.getValue().losses())).toList();
    }
    private static void send(ServerPlayer p,CoinState state) {
        if(p.connection.hasChannel(CoinState.TYPE)) PacketDistributor.sendToPlayer(p,state);
    }
    private static void message(ServerPlayer p,MutableComponent text,int tier) {
        p.displayClientMessage(Component.literal("◆ ").append(text).append(" ").append(Component.translatable("mastery.coin.open")
                .withStyle(s->s.withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/mastery coin"))))
                .withStyle(s->s.withColor(TrophyTier.color(tier))),false);
    }
    private CoinServer() {}
}
