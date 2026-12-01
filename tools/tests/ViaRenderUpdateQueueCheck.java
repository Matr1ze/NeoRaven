package xyz.daikirai.via.modern;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Exact render-section coverage, independent of a display, server, and Minecraft globals. */
public final class ViaRenderUpdateQueueCheck {
    private static int assertions;
    public static void main(String[] args) {
        ViaRenderUpdateQueue queue=new ViaRenderUpdateQueue();
        Set<String> expected=new HashSet<String>();
        Random random=new Random(0xB00F);
        for(int i=0;i<2000;i++) {
            int x=random.nextInt(257)-128,z=random.nextInt(257)-128,y=random.nextInt(401)-80;
            int[] range={x,y,z,x+random.nextInt(40),y+random.nextInt(80),z+random.nextInt(40)};
            queue.add(range[0],range[1],range[2],range[3],range[4],range[5]);
            add(expected,range,false);
        }
        Set<String> actual=new HashSet<String>();
        for(int[] range:queue.drain())add(actual,range,true);
        require(actual.equals(expected),"Merging preserves every and only dirty native section, including negative coordinates and height limits");
        require(queue.drain().isEmpty(),"A second tick never repeats drained render work");
        queue.add(0,0,0,15,15,15);queue.clear();
        require(queue.drain().isEmpty(),"A world-epoch clear cancels pending work");
        queue.add(0,0,0,15,15,15);queue.add(0,32,0,15,47,15);
        List<int[]> sparse=queue.drain();
        require(sparse.size()==2&&sparse.get(0)[1]==0&&sparse.get(0)[4]==15&&sparse.get(1)[1]==32,
                "Separated dirty sections never invalidate a clean section between them");
        queue.add(0,-64,0,0,-1,0);queue.add(0,256,0,0,400,0);
        require(queue.drain().isEmpty(),"Source sections outside the native render world are ignored");
        // Match the previous full-chunk invalidation for a 19x19 join burst.
        for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++)
            queue.add((x<<4)-1,0,(z<<4)-1,(x<<4)+16,255,(z<<4)+16);
        List<int[]> joined=queue.drain();
        require(joined.size()==441,"Join burst merges all overlapping dirty columns exactly once");
        int sections=0;
        for(int[] range:joined)sections+=(range[4]>>4)-(range[1]>>4)+1;
        require(sections==7056,"Join burst reduces repeated section visits from 51984 to 7056 without losing coverage");
        System.out.println("PASS ViaRenderUpdateQueueCheck ("+assertions+" assertions; 2000 randomized ranges; join burst 51984 -> "+sections+" section visits; no sockets or OpenGL)");
    }
    private static void add(Set<String> set,int[] r,boolean unique) {
        int low=Math.max(0,r[1]),high=Math.min(255,r[4]);if(low>high)return;
        for(int x=r[0]>>4;x<=r[3]>>4;x++)for(int y=low>>4;y<=high>>4;y++)for(int z=r[2]>>4;z<=r[5]>>4;z++) {
            boolean added=set.add(x+":"+y+":"+z);
            if(unique)require(added,"A dirty section is emitted at most once in a tick");
        }
    }
    private static void require(boolean value,String message) { assertions++;if(!value)throw new AssertionError(message); }
}
