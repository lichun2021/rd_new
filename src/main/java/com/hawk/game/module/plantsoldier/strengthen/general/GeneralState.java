package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import java.math.BigInteger;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;

/** Authored General v1. Pure progression core shared by the live handler and offline tests.
 * Each player is actor-serialized; synchronized methods also protect revision and batch planning.
 * Spend is an in-memory debit, NOT a cross-entity database transaction. */
public final class GeneralState {
    public enum Result { OK, DUPLICATE, CONFLICT, PRECONDITION, ORDER, BALANCE, MAX, INVALID, LOCKED }
    public interface Catalog { Row row(int soldier, int group, int level); }
    public interface Spend { boolean debit(Map<Integer, Long> costs); }
    public static final class Row {
        public final int id, soldier, group, level, baseAtk, baseHp, power;
        public final Map<Integer, Long> costs;
        public final Map<Integer, Integer> effects;
        public Row(int id, int s, int g, int l, Map<Integer, Long> c, Map<Integer, Integer> e, int a, int h, int p) {
            this.id=id; soldier=s; group=g; level=l; costs=Collections.unmodifiableMap(new TreeMap<>(c));
            effects=Collections.unmodifiableMap(new TreeMap<>(e)); baseAtk=a; baseHp=h; power=p;
        }
    }
    private final int soldierType;
    private boolean unlock;
    private int[] levels = new int[5];
    private long revision;
    // Keep the latest 64 successful receipts per soldier to bound the shared SQL TEXT.
    // Older exact retries still fail the monotonic revision guard and never spend again.
    private final Map<String, String> receipts = new TreeMap<>();

    public GeneralState(int soldierType) {
        if (soldierType < 1 || soldierType > 8) throw new IllegalArgumentException("general soldier type");
        this.soldierType = soldierType;
    }
    public static int cfgId(int s, int g, int l) { return 8000000+s*100000+g*1000+l; }
    private static boolean validId(String id) {
        if (id==null || id.length()<1 || id.length()>64) return false;
        for (int i=0; i<id.length(); i++) if (id.charAt(i)<33 || id.charAt(i)>126) return false;
        return true;
    }
    private Result guard(long expected, String id, String fingerprint) {
        if (!validId(id) || expected<0 || revision==Long.MAX_VALUE) return Result.INVALID;
        String old=receipts.get(id);
        if (old!=null) return old.equals(fingerprint) ? Result.DUPLICATE : Result.CONFLICT;
        return expected==revision ? Result.OK : Result.CONFLICT;
    }
    private void commit(String id,String fingerprint) {
        receipts.put(id,fingerprint);
        if(receipts.size()>64) {
            String oldest=null; long oldestRevision=Long.MAX_VALUE;
            for(Map.Entry<String,String> e:receipts.entrySet()) {
                long r=Long.parseLong(e.getValue().split(":")[1]);
                if(r<oldestRevision) {oldest=e.getKey();oldestRevision=r;}
            }
            receipts.remove(oldest);
        }
        revision++;
    }
    public synchronized Result unlock(long expected,String id,boolean prerequisites) {
        String fingerprint="U:"+expected;
        Result result=guard(expected,id,fingerprint); if(result!=Result.OK) return result;
        if (!prerequisites) return Result.PRECONDITION;
        if (unlock) return Result.CONFLICT;
        unlock=true; commit(id,fingerprint); return Result.OK;
    }
    public synchronized Result upgrade(long expected,String id,int currentCfgId,int count,boolean prerequisites,Catalog catalog,Spend spend) {
        String fingerprint="P:"+expected+":"+currentCfgId+":"+count;
        Result result=guard(expected,id,fingerprint); if(result!=Result.OK) return result;
        if(count<1 || count>100) return Result.INVALID;
        if(!unlock) return Result.LOCKED;
        if(!prerequisites) return Result.PRECONDITION;
        int group=0;
        for(int g=1;g<=5;g++) if(cfgId(soldierType,g,levels[g-1])==currentCfgId) group=g;
        if(group==0) return Result.CONFLICT;
        int old=levels[group-1];
        if(old==100 || old+count>100) return Result.MAX;
        for(int g=1;g<group;g++) if(levels[g-1]!=100) return Result.ORDER;
        Map<Integer,Long> costs=new TreeMap<>();
        for(int l=old+1;l<=old+count;l++) {
            Row row=catalog.row(soldierType,group,l);
            if(row==null || row.id!=cfgId(soldierType,group,l) || row.soldier!=soldierType || row.group!=group || row.level!=l) return Result.INVALID;
            for(Map.Entry<Integer,Long> cost:row.costs.entrySet()) {
                if(cost.getValue()<0 || (cost.getKey()!=21065001 && cost.getKey()!=21065002)) return Result.INVALID;
                costs.put(cost.getKey(),Math.addExact(costs.getOrDefault(cost.getKey(),0L),cost.getValue()));
            }
        }
        // Do not mutate the levels, revision, or receipt until the whole path and debit succeed.
        if(!spend.debit(Collections.unmodifiableMap(costs))) return Result.BALANCE;
        levels[group-1]=old+count; commit(id,fingerprint); return Result.OK;
    }
    public int getSoldierType() {return soldierType;}
    public synchronized boolean isUnlock() {return unlock;}
    public synchronized long getRevision() {return revision;}
    public synchronized int getLevel(int group) {if(group<1 || group>5) throw new IllegalArgumentException("group"); return levels[group-1];}
    public synchronized int[] getLevels() {return levels.clone();}
    public synchronized int getRank() {int rank=0;for(int l:levels) if(l==100)rank++;return rank;}
    public synchronized String serialize() {
        JSONObject obj=new JSONObject(true); obj.put("soldierType",soldierType); obj.put("unlock",unlock);
        obj.put("levels",levels); obj.put("revision",revision); obj.put("receipts",new TreeMap<>(receipts)); return obj.toJSONString();
    }
    /** Validate the original JSON number at full precision before any narrowing conversion. */
    private static BigInteger exactInteger(Object raw,BigInteger minimum,BigInteger maximum,String field) {
        if(!(raw instanceof Number) || !raw.toString().matches("[0-9]+")) throw new IllegalArgumentException("General integer "+field);
        BigInteger value=new BigInteger(raw.toString());
        if(value.compareTo(minimum)<0 || value.compareTo(maximum)>0) throw new IllegalArgumentException("General range "+field);
        return value;
    }
    public static int parseSoldierType(Object raw) {
        return exactInteger(raw,BigInteger.ONE,BigInteger.valueOf(8),"soldierType").intValueExact();
    }
    public static GeneralState parse(int soldier,String json) {
        GeneralState state=new GeneralState(soldier); if(json==null || json.trim().isEmpty()) return state;
        try {
            JSONObject obj=JSONObject.parseObject(json);
            if(obj==null || !obj.containsKey("soldierType") || !obj.containsKey("unlock") || !obj.containsKey("revision") || parseSoldierType(obj.get("soldierType"))!=soldier) throw new IllegalArgumentException("general identity/header");
            JSONArray arr=obj.getJSONArray("levels"); if(arr==null || arr.size()!=5) throw new IllegalArgumentException("general levels length");
            if(!(obj.get("unlock") instanceof Boolean)) throw new IllegalArgumentException("general header types");
            state.unlock=obj.getBooleanValue("unlock");
            state.revision=exactInteger(obj.get("revision"),BigInteger.ZERO,BigInteger.valueOf(Long.MAX_VALUE),"revision").longValueExact();
            boolean incomplete=false;
            for(int i=0;i<5;i++) {
                int level=exactInteger(arr.get(i),BigInteger.ZERO,BigInteger.valueOf(100),"level").intValueExact();
                if(level<0 || level>100 || (incomplete && level>0) || (!state.unlock && level>0)) throw new IllegalArgumentException("general invalid progression");
                state.levels[i]=level; if(level<100) incomplete=true;
            }
            JSONObject receipts=obj.getJSONObject("receipts");
            if(receipts!=null && receipts.size()>64) throw new IllegalArgumentException("General receipt capacity");
            if(receipts!=null) for(String key:receipts.keySet()) {
                if(!validId(key) || !(receipts.get(key) instanceof String)) throw new IllegalArgumentException("general receipt");
                String fingerprint=receipts.getString(key);
                if(!fingerprint.matches("U:[0-9]{1,19}|P:[0-9]{1,19}:[0-9]{7}:[0-9]{1,3}")) throw new IllegalArgumentException("General receipt fingerprint");
                String[] parts=fingerprint.split(":");
                long expected=Long.parseLong(parts[1]);
                if(expected<0 || expected>=state.revision) throw new IllegalArgumentException("General receipt revision");
                if(parts[0].equals("P")) {
                    int cfg=Integer.parseInt(parts[2]), count=Integer.parseInt(parts[3]);
                    boolean match=false;
                    for(int g=1;g<=5;g++)if(cfg>=cfgId(soldier,g,0) && cfg<cfgId(soldier,g,100)) match=true;
                    if(!match || count<1 || count>100)throw new IllegalArgumentException("General receipt payload");
                }
                state.receipts.put(key,fingerprint);
            }
            return state;
        } catch(RuntimeException e) {throw new IllegalArgumentException("Malformed General state for soldier "+soldier+"; existing data must not be reset",e);}
    }
    public synchronized Map<Integer,Integer> effects(Catalog catalog) {
        Map<Integer,Integer> result=new TreeMap<>();
        if(unlock) for(int g=1;g<=5;g++) for(Map.Entry<Integer,Integer> e:required(catalog,g).effects.entrySet()) result.merge(e.getKey(),e.getValue(),Math::addExact);
        return Collections.unmodifiableMap(result);
    }
    private Row required(Catalog c,int g) {Row row=c.row(soldierType,g,levels[g-1]); if(row==null) throw new IllegalStateException("Missing General config");return row;}
    public synchronized int baseAtk(Catalog c) {int n=0;if(unlock)for(int g=1;g<=5;g++)n=Math.addExact(n,required(c,g).baseAtk);return n;}
    public synchronized int baseHp(Catalog c) {int n=0;if(unlock)for(int g=1;g<=5;g++)n=Math.addExact(n,required(c,g).baseHp);return n;}
    public synchronized int power(Catalog c) {int n=0;if(unlock)for(int g=1;g<=5;g++)n=Math.addExact(n,required(c,g).power);return n;}
    public void exchangeProgress(GeneralState other) {
        if(other==this)return;
        GeneralState first=soldierType<other.soldierType?this:other, second=first==this?other:this;
        synchronized(first) {synchronized(second) {
            if(revision==Long.MAX_VALUE || other.revision==Long.MAX_VALUE) throw new IllegalStateException("General revision overflow");
            int[] tmp=levels; levels=other.levels; other.levels=tmp;
            boolean u=unlock;unlock=other.unlock;other.unlock=u;
            // Identity, receipts and revision belong to soldier type. Swapping invalidates both request streams.
            revision++;other.revision++;
        }}
    }
}
