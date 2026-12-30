package com.mfqm.morefunquicksandmod.gameplay;

import java.util.SplittableRandom;

/**
 * Vertical part of the 1.7 collision callbacks, expressed as one displacement per tick.
 * Clearance is old player posY minus surface Y. Positive return values point down.
 * X/Z resistance stays in LegacyResistance. Glue and boards have their own solver.
 */
public final class ClassicMotion {
    private ClassicMotion() {}

    // ItemLongStick, ItemLifeJacket and EntityRope in original quicksandIDS order.
    // A jacket value over 10 limits the cap instead of scaling all of the lift.
    private record Gear(int stick, double jacket, int rope) {}
    private static final Gear[] GEAR = new Gear[SinkingMaterial.values().length];
    static {
        String[] ids = ("bog soft_snow dry_quicksand morass quicksand jungle_quicksand liquid_mire " +
                "stable_liquid_mire sinking_slime mire moor sinking_clay tar larvae corrupted_sand " +
                "meat_hole sinking_rug soft_quicksand dense_web swallowing_flesh mucus vore_hole " +
                "tangleroot_moss brown_clay brown_clay wet_peat wax liquid_chocolate slurry mud soft_gravel honey sinky_liquid").split(" ");
        int[] stick = {1,1,1,1,2,3,10,10,5,6,7,6,9,5,10,2,2,3,10,5,5,2,10,1,1,1,6,5,3,3,5,6,1};
        double[] jacket = {10.25,0,0,.3,.5,.4,1.5,1.5,0,.3,.2,.4,0,0,0,0,0,0,0,0,.3,0,0,10.25,10.25,10.25,10.25,.3,.75,.5,.25,.3,.04};
        int[] rope = {7,1,2,20,20,25,5,5,25,25,28,15,30,5,3,5,20,25,30,25,25,5,30,15,15,10,25,25,15,2,25,30,5};
        for (int i=0;i<ids.length;i++) {
            boolean resists = i>=3 && i<=5 || i>=8 && i<=12 || i>=14 && i<=22 || i==26;
            GEAR[SinkingMaterial.byId(ids[i]).ordinal()] = new Gear(stick[i], jacket[i], resists ? rope[i] : 0);
        }
        GEAR[SinkingMaterial.ACID.ordinal()] = new Gear(0,0,0);
    }

    static double jacketFactor(SinkingMaterial material) {
        return material == null || material == SinkingMaterial.GLUE ? 0 : GEAR[material.ordinal()].jacket;
    }

    /** Original armor tick sampled the block 0.75 below the eyes and the one above it. */
    record Buoyancy(double factor, double immersion) {
        static final Buoyancy NONE = new Buoyancy(0, 0);

        double lift(SplittableRandom rng) {
            if (factor <= 0 || immersion <= 0) return 0;
            if (immersion < 1 && rng.nextInt(Math.max(1, (int)(immersion * 10))) == 0) return 0;
            return factor > 10 ? Math.min(immersion / 10, .065 * (factor - 10))
                               : Math.min(immersion / 10, .065) * factor;
        }
    }

    // Per-entity state lives outside network snapshots. A held key cannot start a second jump.
    public static final class Input {
        private long last = Long.MIN_VALUE;
        private boolean held;
        private double previousY;
        private int footing;
        private SinkingMaterial material;
        private Result cached;
        public Result step(SinkingMaterial m, int variant, long tick, long identity, double y, double depth,
                           double height, double speed, boolean turned, boolean jump, boolean sneak,
                           double load, boolean boots, boolean shod, boolean jacket, boolean stick) {
            return step(m, variant, tick, identity, y, depth, height, speed, turned, jump, sneak, load,
                    boots, shod, jacket ? new Buoyancy(jacketFactor(m), depth - (height - .75)) : Buoyancy.NONE, stick);
        }
        Result step(SinkingMaterial m, int variant, long tick, long identity, double y, double depth,
                    double height, double speed, boolean turned, boolean jump, boolean sneak,
                    double load, boolean boots, boolean shod, Buoyancy buoyancy, boolean stick) {
            if (m==SinkingMaterial.GLUE) throw new IllegalArgumentException("Glue uses adhesive motion");
            if (last==tick && material==m) return cached;
            boolean continuous = last==tick-1 && material==m;
            double rise = continuous ? y-previousY : 0;
            if (!continuous) footing=0;
            boolean pressed = jump && (!held || last<tick-1);
            previousY=y; last=tick; held=jump; material=m;
            double c=Math.max(0,height-depth);
            var rng = new SplittableRandom(identity ^ (tick * 0x9E3779B97F4A7C15L));
            var gear=GEAR[m.ordinal()];
            boolean floating=boots && c>=1.3 && switch(m) {
                case BOG, MUD, MIRE, MORASS, SOFT_GRAVEL -> true;
                default -> false;
            };
            boolean moving=speed>.0015 || turned;
            double sink=settle(m,variant,c,speed,moving,turned,tick,rng,jump);
            // Retain the port's synchronized weight units. Preserve the old clearance dependence.
            sink+=Math.clamp(load,0,4)*.009*(c<.75 ? 1 : .4);
            if (floating) sink=Math.min(sink,-.005);
            if (!sneak) sink -= buoyancy.lift(rng);
            int chance=footingPeriod(m,c);
            boolean support=floating || chance>0 && rng.nextInt(chance)==0;
            if (stick && gear.stick>0 && depth>height-1.5 && depth<2.5) {
                double reach=depth-(height-1.5);
                boolean hard=gear.stick>=10 || reach>1.5;
                if (!hard && reach>=1 && sink>0) sink/=2.25;
                support |= rng.nextInt(Math.max(1,(int)(Math.min(reach*gear.stick,1)*(hard?40:20))))==0;
            }
            if (shod && !floating && c<1.3 && tick%(1+(int)(20/Math.max(c*5,.01)))!=0) support=false;
            // Keep a short input window for transient ground contact instead of falsifying onGround.
            footing=support ? 3 : Math.max(0,footing-1);
            boolean launch=pressed && footing>0;
            if (launch) {
                sink-=.42;
                footing=0;
            }
            double suction=0;
            double strength=suctionStrength(m,variant);
            if (strength>0 && (launch || rise>.001)) {
                // MFQM.suctionWorldCheck uses incoming velocity, not the new jump impulse.
                double velocity=rise;
                double scale=Math.max(velocity*10,.25)*(shod ? .5 : 1);
                int period=Math.max(1,(int)(10*scale*scale));
                if (tick%period==0) {
                    double head=1+Math.min(m==SinkingMaterial.TAR ? 1.5 : .75,c);
                    if ((launch || velocity>.2) && rng.nextInt(5)==0) suction+=strength*head;
                    if (rise>.001 && c<1.2 && rng.nextInt(Math.max(10,(int)(c*3)))==0 && rng.nextInt(5)==0)
                        suction+=riseStrength(m,variant)*head;
                }
            }
            cached=new Result(Math.clamp(sink+suction,-.42,.65),suction,launch,floating);
            return cached;
        }
    }
    public record Result(double sink,double suction,boolean launch,boolean floating) {}

    static double rescueLimit(SinkingMaterial m,long tick,long identity) {
        if (m==null || m==SinkingMaterial.GLUE) return Double.POSITIVE_INFINITY;
        int hardness=GEAR[m.ordinal()].rope;
        return hardness>0 && new SplittableRandom(identity+tick).nextInt(1000/hardness)!=0
                ? .01625 : Double.POSITIVE_INFINITY;
    }

    private static int footingPeriod(SinkingMaterial m,double c) {
        int n=switch(m) {
            case BOG -> 5;
            case MUD, SLURRY -> c>=.9 ? 5 : 25;
            case WET_PEAT -> c>=1.2 ? 2 : c>=.9 ? 4 : 50;
            case SOFT_SNOW, LARVAE -> 15;
            case BROWN_CLAY -> c>=1.2 ? 5 : c>=.9 ? 10 : 15;
            case CORRUPTED_SAND -> 10;
            case DRY_QUICKSAND, WAX -> 25;
            case SOFT_GRAVEL -> c>=1.2 ? 20 : c>=.9 ? 25 : 30;
            case SINKING_SLIME -> 125;
            case SINKING_CLAY -> 100;
            case JUNGLE_QUICKSAND -> c>=.9 ? 50 : 75;
            case LIQUID_CHOCOLATE -> c>=.9 ? 55 : 80;
            case TAR, HONEY, MUCUS, ACID, LIQUID_MIRE, STABLE_LIQUID_MIRE, SINKY_LIQUID,
                    VORE_HOLE, MEAT_HOLE, MOOR -> 0;
            default -> 50;
        };
        return n==0 ? 0 : Math.max(1,(int)(n-Math.pow(c,1.5)));
    }

    private static double suctionStrength(SinkingMaterial m,int v) {
        return switch(m) {
            case DRY_QUICKSAND, SOFT_SNOW, LARVAE, ACID, LIQUID_MIRE, STABLE_LIQUID_MIRE,
                    SINKY_LIQUID, MOOR, GLUE -> 0;
            case MUD, VORE_HOLE, MEAT_HOLE -> .1;
            case WET_PEAT -> .2;
            case TAR -> .25;
            case SINKING_SLIME, MUCUS, CORRUPTED_SAND -> .125;
            case BOG -> .025;
            case MIRE -> .025*(1+Math.min(v*2,12));
            case SINKING_CLAY -> .025*Math.max(1,1+(Math.min(v,12)-4)/2);
            default -> .05;
        };
    }
    private static double riseStrength(SinkingMaterial m,int v) {
        return switch(m) {
            case QUICKSAND, SOFT_QUICKSAND, SINKING_RUG, SOFT_GRAVEL, SWALLOWING_FLESH -> .35;
            case JUNGLE_QUICKSAND, TAR, VORE_HOLE, MEAT_HOLE -> .25;
            case LIQUID_CHOCOLATE -> .375;
            case MUD, BROWN_CLAY -> .07;
            case WAX -> .035*(1+v/2.0);
            case MORASS -> .035*(1+v/3);
            case HONEY -> .125;
            default -> suctionStrength(m,v);
        };
    }

    // In 1.7 these impulses preceded the normal .08 gravity and .98 vertical drag.
    // In modern custom travel we own both operations and move just once.
    private static double settle(SinkingMaterial m,int variant,double c,double speed,boolean moving,
                                 boolean turned,long tick,SplittableRandom rng,boolean jump) {
        if (m==SinkingMaterial.LIQUID_MIRE || m==SinkingMaterial.STABLE_LIQUID_MIRE || m==SinkingMaterial.ACID) {
            double wave=Math.sin(tick/(4-rng.nextDouble()*.05));
            double surge=Math.max(0,1.3*Math.sin(tick/(5-rng.nextDouble()*.01)))+.5;
            double buoyancy=.025/(1+speed*25);
            double drag=jump ? .05*surge+.0065 : .0075*wave+
                    (c>=1.3 ? .025 : tick%Math.max(1,(int)(8*(c-.35)/.65))!=0 ? .0065 : 0);
            return .02+drag-buoyancy;
        }
        if (m==SinkingMaterial.SINKY_LIQUID) return .08*.98;
        if (m==SinkingMaterial.VORE_HOLE || m==SinkingMaterial.MEAT_HOLE)
            return moving ? .10 : .08-.0725;
        // BlockMoor only requests web drag. Use the vertical web factor on the gravity step.
        if (m==SinkingMaterial.MOOR) return .08*.05;
        if (m==SinkingMaterial.LARVAE || m==SinkingMaterial.SOFT_SNOW ||
                m==SinkingMaterial.DENSE_WEB || m==SinkingMaterial.TANGLEROOT_MOSS) {
            double lift=switch(m) {
                case LARVAE -> .06;
                case SOFT_SNOW -> c>=1.2 ? .07485 : .085;
                default -> c>=1.2 ? .07485 : c>=.9 ? .075 : .0725;
            };
            if (moving && c<.9) lift/=Math.max(2,5-c);
            return (.08-lift)*.98;
        }
        double divisor=1+speed*switch(m) {
            case MUD -> 5;
            case SOFT_QUICKSAND, SOFT_GRAVEL -> 2;
            case SINKING_CLAY, MUCUS -> 1/1.5;
            default -> .5;
        };
        if (turned && c<.9 && c>0) {
            var p=LegacyResistance.forMaterial(m.id,variant);
            if (p!=null) divisor+=Math.min(p.cap(),5+Math.floor(Math.pow(p.coefficient()*(1.5-c),p.exponent())))*.003;
        }
        double lift;
        if (c>=.9) {
            double boundary=switch(m) {
                case MUD, BOG, TAR, HONEY, MUCUS, SLURRY -> 1.3;
                case SINKING_SLIME -> 1.25;
                default -> 1.2;
            };
            boolean shallow=c>=boundary;
            lift=switch(m) {
                case SOFT_QUICKSAND -> .0735;
                case MUD -> tick%8==0 ? .07485 : .075;
                case QUICKSAND, BROWN_CLAY -> shallow ? (tick%4==0 ? .07485 : .075) : (tick%2==0 ? .0748 : .075);
                case HONEY -> shallow ? .0735 : .07375;
                case TAR -> shallow ? .0745 : .075;
                case SLURRY -> shallow ? .0745 : .07475;
                case SOFT_GRAVEL -> shallow ? .073 : .07485;
                case WAX, SINKING_SLIME -> shallow ? .075 : .0725;
                case DRY_QUICKSAND, CORRUPTED_SAND, SINKING_RUG -> .07485;
                case MORASS -> moving ? .0725*1.025/(divisor*2+.075) : .085;
                case MIRE -> .0725*1.01/(moving ? divisor+.075 : 1);
                default -> .075;
            };
            double factor=Math.max(c-.5,.75);
            if (m==SinkingMaterial.SOFT_QUICKSAND && shallow)
                lift/=Math.max(1,(divisor-1)*factor*1.01*17.5)*Math.pow(Math.max(c/1.475,1),2);
            else if (m==SinkingMaterial.TAR) lift/=Math.max(1,c*7/9);
            else if (m!=SinkingMaterial.MORASS && m!=SinkingMaterial.MIRE) {
                double resistance=switch(m) {
                    case SOFT_QUICKSAND -> divisor*2-1;
                    case MUD -> (divisor/3-1)*35;
                    case HONEY -> (divisor/3-1)*87.5;
                    default -> divisor-1;
                };
                lift/=Math.max(1,resistance*factor*1.6)*Math.pow(Math.max(c/1.25,1),2);
            }
        } else {
            boolean deep=c<.5;
            boolean pulse=tick%Math.clamp((int)(8-c*8),1,4)==0;
            double multiplier=switch(m) {
                case MUD -> deep ? (pulse ? 1.01 : 1.05) : (pulse ? .95 : 1);
                case HONEY -> .85;
                case DRY_QUICKSAND, CORRUPTED_SAND, SLURRY -> .9;
                case WAX -> deep ? 1.01 : .98;
                case WET_PEAT -> .5+Math.clamp((.75-c)*2+.05,0,.55);
                case SINKING_CLAY -> 1;
                case TAR, MUCUS, JUNGLE_QUICKSAND, SWALLOWING_FLESH -> 1.01;
                case QUICKSAND, BROWN_CLAY -> deep || !pulse ? 1.05 : 1.01;
                default -> pulse ? 1.01 : 1.05;
            };
            double hardness=switch(m) {
                case MUD, BROWN_CLAY, SLURRY -> 2;
                case BOG, DRY_QUICKSAND -> 1;
                case WAX -> 1+variant/2.0;
                case MORASS -> 1+variant/3;
                case MIRE -> 1+Math.min(variant*2,12);
                default -> 10;
            };
            lift=(deep || rng.nextInt(Math.max(1,(int)(c*5/hardness)))==0 ? .0725 : .075)*multiplier;
            if (moving) {
                double extra=switch(m) {
                    case HONEY, DRY_QUICKSAND, CORRUPTED_SAND, SLURRY -> .25;
                    case MUD -> deep ? .025 : .25;
                    case BOG -> .01;
                    case TAR, MUCUS -> .05;
                    case SINKING_SLIME -> deep ? .01 : .05;
                    case MIRE, WAX, SINKING_CLAY -> .075;
                    default -> deep ? .025 : .075;
                };
                if (m==SinkingMaterial.SOFT_QUICKSAND) divisor*=deep ? 16 : 4;
                lift/=divisor+extra;
            }
        }
        return (.08-lift)*.98;
    }
}
