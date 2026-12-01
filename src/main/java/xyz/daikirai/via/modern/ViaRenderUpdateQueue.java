package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Coalesces source-only render dirtiness at the same 16-block granularity as RenderGlobal. */
final class ViaRenderUpdateQueue {
    private final Map<Long,Integer> columns = new LinkedHashMap<Long,Integer>();

    void add(int x1,int y1,int z1,int x2,int y2,int z2) {
        // The native 1.8 render world has sixteen sections, even for a taller source world.
        y1=Math.max(0,y1);y2=Math.min(255,y2);
        if(x1>x2||y1>y2||z1>z2)return;
        int mask=((1<<((y2>>4)+1))-1)&~((1<<(y1>>4))-1);
        for(int x=x1>>4;x<=x2>>4;x++)for(int z=z1>>4;z<=z2>>4;z++) {
            long key=((long)x<<32)|(z&0xFFFFFFFFL);
            Integer previous=columns.get(key);
            columns.put(key,(previous==null?0:previous)|mask);
        }
    }

    /**
     * Drains at most {@code maxRanges} section ranges.  Keeping the remainder in the map is
     * intentional: applying every invalidation from a burst in one client tick moves the work
     * back onto the render thread and defeats the asynchronous chunk decode.
     */
    List<int[]> drain(int maxRanges) {
        if (maxRanges <= 0 || columns.isEmpty()) return new ArrayList<int[]>(0);
        List<int[]> result=new ArrayList<int[]>(Math.min(columns.size(),maxRanges));
        Iterator<Map.Entry<Long,Integer>> entries=columns.entrySet().iterator();
        while(entries.hasNext() && result.size()<maxRanges) {
            Map.Entry<Long,Integer> entry=entries.next();
            int x=(int)(entry.getKey()>>32),z=(int)(long)entry.getKey();
            int remaining=entry.getValue();
            for(int y=0;y<16 && result.size()<maxRanges;) {
                if((remaining&(1<<y))==0){y++;continue;}
                int start=y;
                while(y+1<16&&(remaining&(1<<(y+1)))!=0)y++;
                int end=y;
                result.add(new int[]{x<<4,start<<4,z<<4,(x<<4)+15,(end<<4)+15,(z<<4)+15});
                int width=end-start+1;
                int consumed=((1<<width)-1)<<start;
                remaining&=~consumed;
                y++;
            }
            if(remaining==0) entries.remove();
            else entry.setValue(remaining);
        }
        return result;
    }

    List<int[]> drain() { return drain(Integer.MAX_VALUE); }

    void clear() { columns.clear(); }
}
