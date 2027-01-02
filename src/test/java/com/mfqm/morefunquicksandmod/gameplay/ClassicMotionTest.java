package com.mfqm.morefunquicksandmod.gameplay;

import static com.mfqm.morefunquicksandmod.gameplay.SinkingMaterial.*;

public final class ClassicMotionTest {
    private static void check(boolean ok,String label) {
        if (!ok) throw new AssertionError(label);
    }
    private static ClassicMotion.Result sample(SinkingMaterial m, double d, double speed, boolean jacket, boolean stick) {
        return new ClassicMotion.Input().step(m,0,21,44,64,d,1.62,speed,false,false,false,0,false,false,jacket,stick);
    }
    public static void main(String[] args) {
        for (var m : SinkingMaterial.values()) {
            for (int variant=0; variant<16; variant++) {
                var resistance=LegacyResistance.forMaterial(m.id,variant);
                double previous=Double.MAX_VALUE;
                for (double depth : new double[]{.1,.5,1,1.6,2,4,8}) {
                    var result=SinkingMotion.withResistance(m.motion,resistance,1.62,depth,false,.01);
                    double scale=result.horizontalScale();
                    double traction=m.playerTraction(scale);
                    check(traction>0 && traction<=previous, m+" traction vs depth");
                    previous=traction;
                    if (resistance==null || resistance.momentumRetention()>0)
                        check(traction==.2*scale, m+" original steering");
                    else
                        check(traction>.06, m+" minimum crawl");
                    if (m==SINKING_CLAY) check(traction==.10+2.25*scale, "clay calibration");
                }
            }
        }
        check(DENSE_WEB.playerTraction(.03)<QUICKSAND.playerTraction(.03), "web resists movement more than sand");
        int cases=0;
        for(var m:SinkingMaterial.values()) {
            if(m==GLUE) continue;
            for(int v:new int[]{0,3,7,12}) for(double depth:new double[]{.05,.30,.6,.86,1.25,1.7,2.8}) {
                var a=new ClassicMotion.Input();
                var b=new ClassicMotion.Input();
                for(int t=0;t<120;t++) {
                    boolean jump=t%12<6;
                    var x=a.step(m,v,t,89,62+.02*t,depth,1.62,.02,true,jump,false,1,false,false,false,false);
                    var y=b.step(m,v,t,89,62+.02*t,depth,1.62,.02,true,jump,false,1,false,false,false,false);
                    check(x.equals(y),"repeatability "+m);
                    check(x.sink()>=-.42 && x.sink()<=.65,"bound "+m);
                    if(jump && t%12!=0)check(!x.launch(),"held jump");
                    cases++;
                }
            }
        }
        double still=sample(QUICKSAND,1.25,0,false,false).sink();
        check(Math.abs(still-(.08-.0725*1.05)*.98)<1e-9,"deep quicksand lift");
        check(sample(SOFT_QUICKSAND,1.25,.03,false,false).sink()>sample(QUICKSAND,1.25,.03,false,false).sink(),"soft sand struggle");
        check(sample(QUICKSAND,1.25,0,true,false).sink()<0,"jacket floats");
        check(sample(TAR,1.25,0,true,false).sink()==sample(TAR,1.25,0,false,false).sink(),"tar rejects jacket");
        check(Math.abs(sample(QUICKSAND,1.25,0,false,true).sink()*2.25-still)<1e-9,"stick drag");
        check(new ClassicMotion.Input().step(MUD,0,1,1,62,.2,1.62,0,false,false,false,0,true,true,false,false).floating(),"shallow boot support");
        int natural=0, assisted=0, suction=0, capped=0;
        for(int id=1;id<=10000;id++) {
            for(int gear=0;gear<2;gear++) {
                var in=new ClassicMotion.Input();
                var r=in.step(QUICKSAND,0,176,id,64,.4,1.62,0,false,true,false,0,false,false,false,gear==1);
                if(r.launch()) { if(gear==1) assisted++; else natural++; }
            }
            var in=new ClassicMotion.Input();
            in.step(QUICKSAND,0,1,id,64,1,1.62,0,false,false,false,0,false,false,false,false);
            var up=in.step(QUICKSAND,0,2,id,64.02,.98,1.62,0,false,false,false,0,false,false,false,false);
            if(up.suction()>0)suction++;
            check(up==in.step(QUICKSAND,0,2,id,64.02,.98,1.62,0,false,false,false,0,false,false,false,false),"duplicate collision");
            if(ClassicMotion.rescueLimit(QUICKSAND,42,id)==.01625)capped++;
            check(Double.isInfinite(ClassicMotion.rescueLimit(GLUE,42,id)),"no cap for glue");
        }
        check(natural>100 && assisted>natural*2,"intermittent footing");
        check(suction>135 && suction<270,"one in fifty rising suction");
        check(capped>9700 && capped<9900,"legacy rope resistance");
        System.out.printf("Classic physics: %d steps, per 10000: natural=%d stick=%d suction=%d capped=%d%n",cases,natural,assisted,suction,capped);
    }
}
