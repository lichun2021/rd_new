package com.hawk.game.module.starsplane;

import java.util.*;
import org.hawk.config.HawkConfigManager;
import com.hawk.game.config.*;

/** Source-derived SLF queries. No deductions, mutable player state or network side effects.
 * Target adapters and strict validation are authored; attributes are checked against ab19 bytecode.
 */
public final class StarsPlaneRules {
    public static final int SLOT_COUNT = 3;
    public static final int MAX_COMMANDERS = 16;
    private final StarsPlaneConstCfg constants;
    private final Map<Integer, StarsPlaneAirportLevelCfg> airports = new TreeMap<>();
    private final Map<Integer, StarsPlaneFighterCfg> fighters = new TreeMap<>();
    private final Map<Integer, SortedMap<Integer, StarsPlaneFighterLevelCfg>> levels = new TreeMap<>();
    private final Map<Integer, SortedMap<Integer, StarsPlaneFighterStarCfg>> stars = new TreeMap<>();
    private final Map<Integer, SortedMap<Integer, StarsPlaneFighterSkillCfg>> skills = new TreeMap<>();

    public static final class Cost {
        public final int type, id, count;
        private Cost(int type, int id, int count) { this.type=type; this.id=id; this.count=count; }
    }
    public static final class Fighter {
        public final int id, level, star, stage;
        public Fighter(int id,int level,int star,int stage) { this.id=id;this.level=level;this.star=star;this.stage=stage; }
    }
    public static final class Stats {
        public final Map<Integer,Double> attributes, skillEffects;
        public final int power, skillLevel, nextStar, nextStage;
        public final boolean starMax, levelMax;
        public final String icon, spine;
        private Stats(Map<Integer,Double> attributes, Map<Integer,Double> effects, int power, int skill,
                      StarsPlaneFighterStarCfg next, boolean levelMax, String icon, String spine) {
            this.attributes=Collections.unmodifiableMap(attributes);this.skillEffects=Collections.unmodifiableMap(effects);
            this.power=power;this.skillLevel=skill;this.nextStar=next==null?-1:next.getStars();
            this.nextStage=next==null?-1:next.getStage();this.starMax=next==null;this.levelMax=levelMax;
            this.icon=icon;this.spine=spine;
        }
    }
    private static final class Snapshot {
        final StarsPlaneConstCfg constRef;
        final StarsPlaneAirportLevelCfg airport0;
        final StarsPlaneFighterCfg fighter0;
        final StarsPlaneFighterLevelCfg level0;
        final StarsPlaneFighterStarCfg star0;
        final StarsPlaneFighterSkillCfg skill0;
        final StarsPlaneRules rules;
        Snapshot(StarsPlaneConstCfg c, StarsPlaneAirportLevelCfg a, StarsPlaneFighterCfg f,
                 StarsPlaneFighterLevelCfg l, StarsPlaneFighterStarCfg s, StarsPlaneFighterSkillCfg k, StarsPlaneRules r) {
            this.constRef=c;this.airport0=a;this.fighter0=f;this.level0=l;this.star0=s;this.skill0=k;this.rules=r;
        }
    }
    private static volatile Snapshot cached;

    /** 热更感知的缓存快照，避免高频属性/战斗读取重复全表扫描。 */
    public static StarsPlaneRules current() {
        HawkConfigManager cm = HawkConfigManager.getInstance();
        StarsPlaneConstCfg c = cm.getKVInstance(StarsPlaneConstCfg.class);
        StarsPlaneAirportLevelCfg a = cm.getConfigByIndex(StarsPlaneAirportLevelCfg.class, 0);
        StarsPlaneFighterCfg f = cm.getConfigByIndex(StarsPlaneFighterCfg.class, 0);
        StarsPlaneFighterLevelCfg l = cm.getConfigByIndex(StarsPlaneFighterLevelCfg.class, 0);
        StarsPlaneFighterStarCfg s = cm.getConfigByIndex(StarsPlaneFighterStarCfg.class, 0);
        StarsPlaneFighterSkillCfg k = cm.getConfigByIndex(StarsPlaneFighterSkillCfg.class, 0);
        Snapshot snap = cached;
        if (snap != null && snap.constRef == c && snap.airport0 == a && snap.fighter0 == f
                && snap.level0 == l && snap.star0 == s && snap.skill0 == k) {
            return snap.rules;
        }
        StarsPlaneRules loaded = load(cm);
        cached = new Snapshot(c, a, f, l, s, k, loaded);
        return loaded;
    }

    public static void clearCache() { cached = null; }

    /** Capture one validated config generation; callers replace this object on reload. */
    public static StarsPlaneRules load(HawkConfigManager cm) { return new StarsPlaneRules(cm); }
    private StarsPlaneRules(HawkConfigManager cm) {
        Iterator<StarsPlaneConstCfg> ci=cm.getConfigIterator(StarsPlaneConstCfg.class);
        require(ci!=null && ci.hasNext(),"missing constants");constants=ci.next();require(!ci.hasNext(),"duplicate constants");
        for(Iterator<StarsPlaneAirportLevelCfg> i=cm.getConfigIterator(StarsPlaneAirportLevelCfg.class);i.hasNext();) {
            StarsPlaneAirportLevelCfg c=i.next();unique(airports,c.getId(),c);
        }
        for(Iterator<StarsPlaneFighterCfg> i=cm.getConfigIterator(StarsPlaneFighterCfg.class);i.hasNext();) {
            StarsPlaneFighterCfg c=i.next();unique(fighters,c.getId(),c);
        }
        for(Iterator<StarsPlaneFighterLevelCfg> i=cm.getConfigIterator(StarsPlaneFighterLevelCfg.class);i.hasNext();) {
            StarsPlaneFighterLevelCfg c=i.next();unique(group(levels,c.getPlanId()),c.getLevel(),c);
        }
        for(Iterator<StarsPlaneFighterStarCfg> i=cm.getConfigIterator(StarsPlaneFighterStarCfg.class);i.hasNext();) {
            StarsPlaneFighterStarCfg c=i.next();require(c.getStars()>=0&&c.getStars()<100&&c.getStage()>=0&&c.getStage()<100,"invalid star-stage");
            require(Double.isFinite(c.getBaseAttrsRate())&&c.getBaseAttrsRate()>=1,"invalid star multiplier");
            unique(group(stars,c.getPlanId()),c.getStars()*100+c.getStage(),c);
        }
        for(Iterator<StarsPlaneFighterSkillCfg> i=cm.getConfigIterator(StarsPlaneFighterSkillCfg.class);i.hasNext();) {
            StarsPlaneFighterSkillCfg c=i.next();unique(group(skills,c.getPlanId()),c.getLevel(),c);
        }
        require(constants.getPlanNum()>0&&constants.getPlanNum()<=8,"invalid plan count");
        require(!airports.isEmpty()&&!fighters.isEmpty(),"missing source tables");
        for(int n=1;n<=airports.size();n++){StarsPlaneAirportLevelCfg c=airport(n);add(new TreeMap<Integer,Double>(),c.getAttrs(),1);if(n<airports.size())cost(c.getCostItems(),null);}
        for(StarsPlaneFighterCfg c: fighters.values()) {
            require(levels.containsKey(c.getLevelPlanId())&&stars.containsKey(c.getStarPlanId())&&skills.containsKey(c.getSkillPlanId()),"missing fighter plan");
            SortedMap<Integer,StarsPlaneFighterLevelCfg> ls=levels.get(c.getLevelPlanId());
            for(int n=1;n<=ls.size();n++){require(ls.containsKey(n),"level gap");if(n<ls.size())cost(ls.get(n).getCostItems(),null);}
            require(stars.get(c.getStarPlanId()).containsKey(0),"missing initial star");
            unlockCost(c.getId());
            for(StarsPlaneFighterStarCfg st:stars.get(c.getStarPlanId()).values()) {
                fighter(new Fighter(c.getId(),1,st.getStars(),st.getStage()));
                if(st.getStars()!=0||st.getStage()!=0)cost(c.getFragmentItemId(),st.getCostNumber());
            }
        }
    }
    private static <T> SortedMap<Integer,T> group(Map<Integer,SortedMap<Integer,T>> all,int id) {
        SortedMap<Integer,T> g=all.get(id);if(g==null){g=new TreeMap<>();all.put(id,g);}return g;
    }
    private static <T> void unique(Map<Integer,T> map,int key,T value) {require(!map.containsKey(key),"duplicate config key");map.put(key,value);}
    private static void require(boolean value,String reason) {if(!value)throw new IllegalArgumentException(reason);}
    private static void add(Map<Integer,Double> target,String text,double rate) {
        if(text==null||text.isEmpty())return;
        for(String token:text.split(",",-1)) {
            String[] p=token.split("_",-1);require(p.length==2,"invalid effect");
            int id=Integer.parseInt(p[0]);double value=Double.parseDouble(p[1])*rate;
            require(id>0&&Double.isFinite(value),"invalid effect value");
            double total=target.getOrDefault(id,0.0)+value;require(Double.isFinite(total),"effect overflow");target.put(id,total);
        }
    }
    private static List<Cost> cost(String text,Integer override) {
        require(text!=null&&!text.isEmpty(),"missing cost");List<Cost> result=new ArrayList<>();
        for(String token:text.split(",",-1)) {
            String[] p=token.split("_",-1);require(p.length==3,"invalid cost");
            int type=Integer.parseInt(p[0]),id=Integer.parseInt(p[1]),base=Integer.parseInt(p[2]),count=override==null?base:override;
            require(type>0&&id>0&&base>0&&count>0,"invalid cost amount");result.add(new Cost(type,id,count));
        }
        return Collections.unmodifiableList(result);
    }
    public int planCount(){return constants.getPlanNum();}
    public int unlockBaseLevel(){return constants.getUnlockBaseLevel();}
    public boolean baseUnlocked(int level){return level>=constants.getUnlockBaseLevel();}
    public boolean hasAirport(int level){return airports.containsKey(level);}
    public int maxAirportLevel(){return airports.size();}
    public StarsPlaneAirportLevelCfg airport(int level){StarsPlaneAirportLevelCfg c=airports.get(level);require(c!=null,"invalid airport");return c;}
    public Map<Integer,Double> airportAttributes(int level){Map<Integer,Double> r=new TreeMap<>();add(r,airport(level).getAttrs(),1);return Collections.unmodifiableMap(r);}
    public boolean slotUnlocked(int level,int slot) {
        airport(level);require(slot>=1&&slot<=SLOT_COUNT,"invalid slot");
        return level>=(slot==1?constants.getUnlockSlot1():slot==2?constants.getUnlockSlot2():constants.getUnlockSlot3());
    }
    public int unlockedSlotCount(int level) {
        int count = 0;
        for (int s = 1; s <= SLOT_COUNT; s++) {
            if (slotUnlocked(level, s)) {
                count++;
            }
        }
        return count;
    }
    public boolean hasFighter(int id){return fighters.containsKey(id);}
    public Set<Integer> allFighterIds(){return Collections.unmodifiableSet(fighters.keySet());}
    public StarsPlaneFighterCfg fighterCfg(int id){return config(id);}
    public int maxFighterLevel(int id){return levels.get(config(id).getLevelPlanId()).lastKey();}
    public StarsPlaneFighterStarCfg maxStarCfg(int id){SortedMap<Integer,StarsPlaneFighterStarCfg> sg=stars.get(config(id).getStarPlanId());return sg.get(sg.lastKey());}
    private StarsPlaneFighterCfg config(int id){StarsPlaneFighterCfg c=fighters.get(id);require(c!=null,"invalid fighter");return c;}
    public Stats fighter(Fighter f) {
        require(f!=null&&f.level>0&&f.star>=0&&f.star<100&&f.stage>=0&&f.stage<100,"invalid fighter state");
        StarsPlaneFighterCfg c=config(f.id);StarsPlaneFighterLevelCfg lv=levels.get(c.getLevelPlanId()).get(f.level);
        SortedMap<Integer,StarsPlaneFighterStarCfg> sg=stars.get(c.getStarPlanId());int key=f.star*100+f.stage;
        StarsPlaneFighterStarCfg st=sg.get(key);require(lv!=null&&st!=null,"invalid fighter state");
        Map<Integer,Double> attrs=new TreeMap<>();add(attrs,lv.getBaseAttrs(),st.getBaseAttrsRate());add(attrs,lv.getFixedAttr(),1);add(attrs,st.getStarAttr(),1);
        StarsPlaneFighterSkillCfg skill=null;
        for(StarsPlaneFighterSkillCfg s:skills.get(c.getSkillPlanId()).values())
            if((f.star>s.getStar()||(f.star==s.getStar()&&f.stage>=s.getStage()))&&(skill==null||s.getLevel()>skill.getLevel()))skill=s;
        SortedMap<Integer,StarsPlaneFighterStarCfg> tail=sg.tailMap(key+1);StarsPlaneFighterStarCfg next=tail.isEmpty()?null:tail.get(tail.firstKey());
        Map<Integer,Double> effects=new TreeMap<>();if(skill!=null)add(effects,skill.getEffect(),1);
        String[] spines=c.getCitySpine().split(",");require(spines.length>0,"missing spine");
        return new Stats(attrs,effects,Math.addExact(lv.getPower(),st.getPower()),skill==null?0:skill.getLevel(),next,
            !levels.get(c.getLevelPlanId()).containsKey(f.level+1),next==null?c.getMaxIcon():c.getIcon(),next==null?spines[spines.length-1]:spines[0]);
    }
    public List<Cost> unlockCost(int id){StarsPlaneFighterCfg c=config(id);return cost(c.getFragmentItemId(),c.getUnlockFragmentCount());}
    public List<Cost> airportCost(int level){StarsPlaneAirportLevelCfg c=airport(level);require(airports.containsKey(level+1),"airport max");return cost(c.getCostItems(),null);}
    public List<Cost> levelCost(int id,int level){Stats v=fighter(new Fighter(id,level,0,0));require(!v.levelMax,"fighter max");return cost(levels.get(config(id).getLevelPlanId()).get(level).getCostItems(),null);}
    public List<Cost> starCost(int id,int star,int stage) {
        Stats s=fighter(new Fighter(id,1,star,stage));require(!s.starMax,"star max");StarsPlaneFighterCfg c=config(id);
        return cost(c.getFragmentItemId(),stars.get(c.getStarPlanId()).get(s.nextStar*100+s.nextStage).getCostNumber());
    }
    public Map<Integer,Double> ownedAttributes(Collection<Fighter> owned) {
        require(owned!=null,"missing owned fighters");Set<Integer> seen=new HashSet<>();Map<Integer,Double> total=new TreeMap<>();
        for(Fighter f:owned){Stats s=fighter(f);require(seen.add(f.id),"duplicate fighter");for(Map.Entry<Integer,Double> e:s.attributes.entrySet())total.put(e.getKey(),total.getOrDefault(e.getKey(),0.0)+e.getValue());}
        return Collections.unmodifiableMap(total);
    }
    public void validatePlan(int airportLevel,int[] slots,Collection<Fighter> owned) {
        airport(airportLevel);require(slots!=null&&slots.length==3,"invalid slots");ownedAttributes(owned);
        Set<Integer> available=new HashSet<>(),used=new HashSet<>();for(Fighter f:owned)available.add(f.id);
        for(int i=0;i<slots.length;i++)if(slots[i]!=0)require(slotUnlocked(airportLevel,i+1)&&available.contains(slots[i])&&used.add(slots[i]),"locked, unowned or duplicate fighter");
    }
}
