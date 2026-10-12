package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.game.CoinToss;
import java.util.*;

public final class CoinGameScreen extends JournalScreen {
    private final Screen parent;
    private final CoinSession session;
    private final TrophyVisuals visuals=new TrophyVisuals();
    private final CoinFlight networkFlight=new CoinFlight();
    private final TrophyToyEffects particles=new TrophyToyEffects();
    private CoinState state;
    private UUID animated=CoinAction.NONE, opponent=CoinAction.NONE;
    private boolean network, picking, ranking, choiceHeads=true, networkLanded;
    private int x,y,w,h,medalPage,playerPage,rightX,rightW,coinX;
    private String query="";
    private long lastFrame;
    public CoinGameScreen(Screen parent,CoinSession session,boolean network) {
        super(Component.translatable("mastery.coin.title")); this.parent=parent; this.session=session; this.network=network;
        state=CoinClient.state();
    }
    @Override protected void init() {
        prepareJournal();
        w=JOURNAL_WIDTH; h=JOURNAL_HEIGHT; x=(width-w)/2; y=(height-h)/2;
        rightX=w/2+8; rightW=w-rightX-18; coinX=rightX/2;
        lastFrame=System.nanoTime();
        if(session.medal.isEmpty() && !medals().isEmpty()) session.medal=medals().getFirst().id();
        rebuild();
        if(network) { if(state!=null) update(state); CoinClient.refresh(); }
    }
    private List<EntryView> medals() {
        if(minecraft==null || minecraft.player==null) return List.of();
        return MasteryClient.entries(minecraft.player.getUUID()).values().stream().filter(e->e.researchedAt()>0 && e.tier()>0)
                .sorted(Comparator.comparing(e->e.displayName().getString())).toList();
    }
    private List<EntryView> filtered() {
        return medals().stream().filter(e->e.displayName().getString().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).toList();
    }
    private EntryView selected() { return medals().stream().filter(e->e.id().equals(session.medal)).findFirst().orElse(null); }
    private boolean busy() { return network?networkFlight.active() || state!=null && state.phase()!=CoinState.Phase.LOBBY && state.phase()!=CoinState.Phase.RESULT:session.flight.active(); }
    private InkButton button(int bx,int by,int bw,String key,Runnable action) {
        return addRenderableWidget(new InkButton(x+bx,y+by,bw,18,Component.translatable(key),action));
    }
    private void rebuild() {
        clearWidgets();
        button(12,6,51,"mastery.inspect.back",this::onClose);
        button(w-28,6,16,"×",this::onClose);
        var solo=button(12,32,(w-156)/2,"mastery.coin.solo",()->{ network=false; picking=false; rebuild(); });
        solo.selected=!network; solo.active=!busy();
        var multi=button(16+(w-156)/2,32,(w-156)/2,"mastery.coin.multi",()->{ network=true; picking=false; state=CoinClient.state(); rebuild(); if(state!=null) update(state); CoinClient.refresh(); });
        multi.selected=network; multi.active=!busy();
        var choose=button(w-136,32,124,"mastery.coin.choose",()->{ picking=!picking; query=""; medalPage=0; rebuild(); });
        choose.active=!busy(); choose.selected=picking;
        choose.setTooltip(Tooltip.create(Component.translatable("mastery.coin.choose_hint")));
        if(picking) { picker(); return; }
        var help=button(12,h-26,20,"?",()->{});
        help.setTooltip(Tooltip.create(Component.translatable(network?"mastery.coin.world_hint":"mastery.coin.session_hint")));
        if(!network || state==null || state.phase()==CoinState.Phase.LOBBY) {
            int sy=network?61:108;
            var heads=button(rightX,sy,(rightW-4)/2,"mastery.coin.heads",()->{ if(network) choiceHeads=true; else session.choiceHeads=true; rebuild(); });
            var tails=button(rightX+(rightW+4)/2,sy,(rightW-4)/2,"mastery.coin.tails",()->{ if(network) choiceHeads=false; else session.choiceHeads=false; rebuild(); });
            heads.selected=network?choiceHeads:session.choiceHeads; tails.selected=!heads.selected;
            heads.active=tails.active=!busy();
            heads.setTooltip(Tooltip.create(Component.translatable("mastery.coin.heads_hint")));
            tails.setTooltip(Tooltip.create(Component.translatable("mastery.coin.tails_hint")));
        }
        if(!network) {
            var toss=button(rightX,h-26,rightW,"mastery.coin.toss",()->{
                if(selected()==null || session.flight.active()) return;
                particles.clear(); session.toss(minecraft.level.random.nextBoolean(),minecraft.level.random.nextLong()); sound(true); rebuild();
            }); toss.active=selected()!=null && !session.flight.active();
            toss.primary();
        } else if(state==null) {
            button(rightX,h-26,rightW,"mastery.coin.refresh",CoinClient::refresh);
        } else switch(state.phase()) {
            case LOBBY -> {
                button(rightX,82,(rightW-4)/2,"mastery.coin.players",()->{ ranking=false; rebuild(); }).selected=!ranking;
                button(rightX+(rightW+4)/2,82,(rightW-4)/2,"mastery.coin.ranking",()->{ ranking=true; rebuild(); }).selected=ranking;
                var list=ranking?state.leaders():state.players();
                playerPage=Math.clamp(playerPage,0,Math.max(0,(list.size()-1)/3));
                for(int i=playerPage*3;i<Math.min(list.size(),playerPage*3+3);i++) {
                    var p=list.get(i);
                    var row=addRenderableWidget(new InkButton(x+rightX,y+102+(i%3)*15,rightW,14,
                            Component.literal((ranking?(i+1)+". ":"")+p.name()+"  "+p.wins()+":"+p.losses()),()->{ opponent=p.id(); rebuild(); }));
                    row.active=!ranking; row.selected=p.id().equals(opponent)&&!ranking;
                    row.setTooltip(Tooltip.create(Component.literal(p.name()).append("\n").append(Component.translatable("mastery.coin.record",p.wins(),p.losses()))));
                }
                if(list.size()>3) {
                    button(rightX,147,22,"‹",()->{ playerPage=Math.max(0,playerPage-1); rebuild(); });
                    button(rightX+26,147,22,"›",()->{ playerPage=Math.min((list.size()-1)/3,playerPage+1); rebuild(); });
                }
                button(w-70,147,58,"mastery.coin.refresh",CoinClient::refresh);
                var invite=button(rightX,h-26,rightW,"mastery.coin.invite",()->{
                    var coin=selected(); if(coin!=null) CoinClient.send(CoinAction.Action.INVITE,opponent,coin.id(),choiceHeads);
                }); invite.active=!ranking && selected()!=null && state.players().stream().anyMatch(p->p.id().equals(opponent));
                invite.primary();
                invite.setTooltip(Tooltip.create(Component.translatable("mastery.coin.invite_hint")));
            }
            case WAITING, INVITED -> {
                if(state.phase()==CoinState.Phase.INVITED) button(rightX,h-49,rightW,"mastery.coin.accept",()->CoinClient.send(CoinAction.Action.ACCEPT,state.match(),"",true)).primary();
                button(rightX,h-26,rightW,state.phase()==CoinState.Phase.INVITED?"mastery.coin.decline":"mastery.coin.cancel",()->CoinClient.send(CoinAction.Action.CANCEL,state.match(),"",true));
            }
            case RESULT -> {
                var again=button(rightX,h-26,rightW,"mastery.coin.again",()->{ animated=CoinAction.NONE; networkLanded=false; CoinClient.refresh(); });
                again.active=!networkFlight.active();
            }
            default -> {}
        }
    }
    private void picker() {
        var search=addRenderableWidget(new EditBox(font,x+36,y+64,w-119,16,Component.translatable("mastery.search")));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false);
        search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED));
        search.setMaxLength(64); search.setValue(query);
        search.setResponder(value->{ query=value; medalPage=0; rebuildPicker(); });
        button(w-75,62,63,"mastery.coin.done",()->{ picking=false; rebuild(); });
        rebuildPicker();
    }
    private void rebuildPicker() {
        // Preserve the focused search widget while replacing only the medal grid.
        for(var child:List.copyOf(children())) if(child instanceof MedalChoice || child instanceof PageButton) removeWidget(child);
        var list=filtered();
        int cols=Math.max(1,(w-20)/40), per=cols*Math.max(1,(h-132)/40);
        medalPage=Math.clamp(medalPage,0,Math.max(0,(list.size()-1)/per));
        for(int i=medalPage*per;i<Math.min(list.size(),(medalPage+1)*per);i++) {
            var e=list.get(i); int n=i-medalPage*per;
            addRenderableWidget(new MedalChoice(x+12+n%cols*40,y+90+n/cols*40,e));
        }
        if(list.size()>per) {
            addRenderableWidget(new PageButton(x+12,y+h-26,"‹",()->{ medalPage=Math.max(0,medalPage-1); rebuildPicker(); }));
            addRenderableWidget(new PageButton(x+w-40,y+h-26,"›",()->{ medalPage=Math.min((list.size()-1)/per,medalPage+1); rebuildPicker(); }));
        }
    }
    private class PageButton extends InkButton {
        PageButton(int bx,int by,String label,Runnable action) { super(bx,by,28,18,Component.literal(label),action); }
    }
    private class MedalChoice extends InkButton {
        private final EntryView entry;
        MedalChoice(int bx,int by,EntryView entry) {
            super(bx,by,36,36,entry.displayName(),()->{ session.medal=entry.id(); picking=false; rebuild(); }); this.entry=entry;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            MasteryUi.medalMount(g,getX(),getY(),36,36);
            if(isHoveredOrFocused() || session.medal.equals(entry.id())) g.fill(getX()+1,getY()+1,getX()+35,getY()+34,MasteryUi.HOVER);
            TrophyEmblem.draw(g,visuals,entry,getX()+3,getY()+3,false);
        }
    }
    public void update(CoinState packet) {
        state=packet;
        if(packet.open()) network=true;
        if(!network || minecraft==null) return;
        boolean newToss=(packet.phase()==CoinState.Phase.FLIPPING || packet.phase()==CoinState.Phase.RESULT) && !animated.equals(packet.match());
        if(newToss) {
            animated=packet.match(); networkLanded=false; particles.clear(); networkFlight.start(packet.tossSeed());
            if(packet.phase()==CoinState.Phase.FLIPPING) sound(true);
            lastFrame=System.nanoTime();
        }
        if(packet.phase()==CoinState.Phase.FLIPPING || packet.phase()==CoinState.Phase.RESULT) networkFlight.result(packet.resultHeads());
        if(newToss) {
            networkFlight.advance(Math.max(0,networkFlight.ticks()/20d-packet.remainingTicks()/20d));
            if(packet.phase()==CoinState.Phase.RESULT) networkFlight.takeImpact();
        }
        if(packet.phase()==CoinState.Phase.FLIPPING) networkFlight.catchUp(Math.max(0,networkFlight.ticks()/20d-packet.remainingTicks()/20d));
        if(packet.phase()!=CoinState.Phase.LOBBY) picking=false;
        rebuild();
    }
    private void sound(boolean launch) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT,launch?1.35f:.75f,.22f)); }
    private void landed(CoinFlight flight) {
        if(flight.outcome()==CoinToss.Outcome.NORMAL) return;
        boolean edge=flight.outcome()==CoinToss.Outcome.EDGE;
        particles.style(edge?7:1);
        particles.ring(x+coinX,y+(edge?145:159),edge?0xFFBDD5FF:0xFFD99A62,edge?26:15,true);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(edge?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.SLIME_BLOCK_FALL,edge?1.6f:.65f,.55f));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(edge?SoundEvents.BELL_RESONATE:SoundEvents.ITEM_BREAK,edge?1.4f:1.25f,.25f));
    }
    private static String rareKey(CoinFlight flight) { return flight.outcome()==CoinToss.Outcome.EDGE?"mastery.coin.edge":"mastery.coin.fumble"; }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        super.renderBackground(g,mx,my,dt);
        long now=System.nanoTime(); double elapsed=Math.max(0,(now-lastFrame)/1_000_000_000d); lastFrame=now;
        particles.advance((float)elapsed);
        if(!network && session.advance(elapsed)) { landed(session.flight); rebuild(); }
        if(network) {
            networkFlight.advance(elapsed);
            if(networkFlight.takeLanding()) { networkLanded=true; landed(networkFlight); rebuild(); }
        }
        MasteryUi.panel(g,x,y,w,h);
        g.drawString(font,title,x+(w-font.width(title))/2,y+11,MasteryUi.INK,false);
        if(picking) {
            boolean focused=children().stream().anyMatch(c->c instanceof EditBox box&&box.isFocused());
            MasteryUi.searchField(g,x+12,y+59,w-91,24,focused);
            if(filtered().isEmpty()) g.drawCenteredString(font,Component.translatable("mastery.coin.no_medals"),x+w/2,y+126,MasteryUi.MUTED);
            super.renderJournal(g,mx,my,dt);
            for(var child:children()) if(child instanceof MedalChoice medal && medal.isMouseOver(mx,my))
                journalTooltip(g,List.of(medal.entry.displayName().withColor(MasteryUi.medalColor(medal.entry))),mx,my);
            return;
        }
        EntryView coin=network && state!=null && state.medal()!=null && state.phase()!=CoinState.Phase.LOBBY?state.medal():selected();
        String owner=network && state!=null && state.medal()!=null && state.phase()!=CoinState.Phase.LOBBY?state.ownerName():TrophyMedal.localOwnerName();
        CoinFlight flight=network?networkFlight:session.flight;
        MasteryUi.displayCase(g,x+12,y+58,rightX-24,h-90);
        MasteryUi.card(g,x+rightX-6,y+58,rightW+12,h-90);
        if(flight.takeImpact()) sound(false);
        journalScissor(g,x+16,y+62,x+rightX-16,y+h-36);
        if(coin!=null) TrophyCoin.draw(g,visuals,coin,owner,x+coinX,y+159,68,flight);
        else g.drawCenteredString(font,Component.translatable("mastery.coin.no_medals_short"),x+coinX,y+123,0xFFB5AB96);
        particles.render(g);
        endJournalScissor(g);
        if(flight.thrown()) g.drawCenteredString(font,flight.active()?Component.translatable(flight.settling()?"mastery.coin.settling":"mastery.coin.flying"):
                flight.outcome()!=CoinToss.Outcome.NORMAL?Component.translatable(rareKey(flight)):
                Component.translatable("mastery.coin.result",Component.translatable(flight.heads()?"mastery.coin.heads":"mastery.coin.tails")),x+coinX,y+66,0xFFF0E3C5);
        if(coin!=null) g.drawCenteredString(font,font.plainSubstrByWidth(coin.displayName().getString(),rightX-28),x+coinX,y+h-42,MasteryUi.medalColor(coin));
        int tx=x+rightX,tw=rightW;
        if(!network) {
            MasteryUi.divider(g,tx,y+101,tw);
            MasteryUi.card(g,tx,y+h-73,tw,32);
            g.drawWordWrap(font,Component.translatable("mastery.coin.solo_help"),tx,y+64,tw,MasteryUi.INK);
            if(session.played && !session.flight.active()) {
                var result=Component.translatable(flight.outcome()!=CoinToss.Outcome.NORMAL?"mastery.coin.draw":session.won?"mastery.coin.win":"mastery.coin.loss");
                g.drawString(font,result,tx+(tw-font.width(result))/2,y+141,session.won?0xFF597A45:MasteryUi.ACCENT,false);
                if(flight.outcome()!=CoinToss.Outcome.NORMAL) MasteryUi.text(g,Component.translatable("mastery.coin.no_score"),tx,y+153,tw,MasteryUi.MUTED);
            }
            MasteryUi.text(g,Component.translatable("mastery.coin.score",session.wins,session.losses),tx+6,y+h-67,tw-12,MasteryUi.INK);
            MasteryUi.text(g,Component.translatable("mastery.coin.streak",session.streak),tx+6,y+h-54,tw-12,MasteryUi.MUTED);
        } else if(state==null) g.drawWordWrap(font,Component.translatable("mastery.coin.loading"),tx,y+73,tw,MasteryUi.MUTED);
        else {
            if(state.phase()==CoinState.Phase.LOBBY && (ranking?state.leaders():state.players()).isEmpty())
                g.drawWordWrap(font,Component.translatable(ranking?"mastery.coin.no_records":"mastery.coin.no_players"),tx,y+105,tw,MasteryUi.MUTED);
            if(state.phase()!=CoinState.Phase.LOBBY) {
                MasteryUi.paragraph(g,Component.translatable("mastery.coin.opponent",state.opponentName()),tx,y+64,tw,2,MasteryUi.INK);
                MasteryUi.text(g,Component.translatable("mastery.coin.your_side",Component.translatable(state.choiceHeads()?"mastery.coin.heads":"mastery.coin.tails")),tx,y+90,tw,MasteryUi.MUTED);
                String key=switch(state.phase()) {
                    case WAITING -> "mastery.coin.waiting"; case INVITED -> "mastery.coin.accept_help";
                    case FLIPPING -> "mastery.coin.flying";
                    case RESULT -> networkLanded?(flight.outcome()!=CoinToss.Outcome.NORMAL?"mastery.coin.draw":state.choiceHeads()==state.resultHeads()?"mastery.coin.win":"mastery.coin.loss"):"mastery.coin.flying";
                    default -> "";
                };
                MasteryUi.paragraph(g,Component.translatable(key),tx,y+110,tw,2,MasteryUi.ACCENT);
                if(state.phase()==CoinState.Phase.RESULT && networkLanded && flight.outcome()!=CoinToss.Outcome.NORMAL)
                    MasteryUi.paragraph(g,Component.translatable(rareKey(flight)+"_help"),tx,y+138,tw,2,MasteryUi.MUTED);
            }
            if(state.phase()!=CoinState.Phase.INVITED) MasteryUi.text(g,Component.translatable("mastery.coin.world_score",state.wins(),state.losses()),tx,y+h-53,tw,MasteryUi.INK);
        }
        if(network && state!=null && !state.notice().isEmpty()) MasteryUi.text(g,Component.translatable(state.notice()),x+38,y+h-21,rightX-48,MasteryUi.MUTED);
        super.renderJournal(g,mx,my,dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {}
    @Override public void onClose() {
        if(picking) { picking=false; rebuild(); return; }
        minecraft.setScreen(parent);
    }
    @Override public void removed() {
        if(state!=null && state.phase()==CoinState.Phase.WAITING) CoinClient.send(CoinAction.Action.CANCEL,state.match(),"",true);
        super.removed();
    }
}
