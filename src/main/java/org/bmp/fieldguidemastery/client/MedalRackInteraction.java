package org.bmp.fieldguidemastery.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Toy gestures use the rendered pendant geometry and never issue equipment requests. */
public final class MedalRackInteraction {
    public record Hit(int slot,String id,float x,float y,float xx,float xy,float yx,float yy) {
        private float determinant() {return xx*yy-xy*yx;}
        float localX(float dx,float dy) {return (yy*dx-yx*dy)/determinant();}
        float localY(float dx,float dy) {return (-xy*dx+xx*dy)/determinant();}
        boolean contains(float mx,float my) {
            if(Math.abs(determinant())<.01f)return false;
            float dx=localX(mx-x,my-y),dy=localY(mx-x,my-y);return dx*dx+dy*dy<=1;
        }
        float radius() {return Math.max((float)Math.hypot(xx,xy),(float)Math.hypot(yx,yy));}
    }
    final MedalSuspension suspension=new MedalSuspension();
    private final List<Hit> hits=new ArrayList<>();
    private Matrix4f inverseGui=new Matrix4f();
    private Hit grabbed;
    private float pressX,pressY,initialRoll,initialPitch;
    private boolean dragged;
    private String selected="";
    void beginFrame(Matrix4f gui) {inverseGui=new Matrix4f(gui).invert();hits.clear();}
    void endFrame() {if(grabbed!=null && hits.stream().noneMatch(h->h.slot==grabbed.slot && h.id.equals(grabbed.id)))cancel();}
    void register(int slot,String id,Matrix4f pendant) {
        var matrix=new Matrix4f(inverseGui).mul(pendant);
        var center=matrix.transformPosition(new Vector3f(0,.023f,-.008f));
        var horizontal=matrix.transformDirection(new Vector3f(.024f,0,0));
        var vertical=matrix.transformDirection(new Vector3f(0,.024f,0));
        hits.add(new Hit(slot,id,center.x,center.y,horizontal.x,horizontal.y,vertical.x,vertical.y));
    }
    public List<Hit> hits() {return List.copyOf(hits);}
    public Hit hit(float x,float y) {
        for(int i=hits.size()-1;i>=0;i--)if(hits.get(i).contains(x,y))return hits.get(i);
        return null;
    }
    public boolean press(float x,float y) {
        grabbed=hit(x,y);if(grabbed==null)return false;
        selected=grabbed.id;pressX=x;pressY=y;dragged=false;
        initialRoll=suspension.roll(grabbed.slot);initialPitch=suspension.pitch(grabbed.slot);return true;
    }
    public void drag(float x,float y) {
        if(grabbed==null)return;
        float dx=x-pressX,dy=y-pressY;dragged|=Math.hypot(dx,dy)>2;
        if(dragged)suspension.hold(grabbed.slot,initialRoll-grabbed.localX(dx,dy)*.32f,
                initialPitch-.08f-Math.abs(grabbed.localY(dx,dy))*.2f);
    }
    public boolean release() {
        if(grabbed==null)return false;
        boolean tapped=!dragged;
        suspension.release();
        if(tapped)suspension.poke(grabbed.slot,-.35f-grabbed.localX(pressX-grabbed.x,pressY-grabbed.y));
        grabbed=null;return tapped;
    }
    public void cancel() {grabbed=null;suspension.release();}
    public void reset() {cancel();suspension.reset();}
    public String selected() {return selected;}
    public boolean holding() {return grabbed!=null;}
    Hit active(float mx,float my) {return grabbed==null?hit(mx,my):hits.stream().filter(h->h.id.equals(grabbed.id)).findFirst().orElse(null);}
}
