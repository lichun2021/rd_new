package com.hawk.game.module.starsplane;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.google.protobuf.ByteString;
import com.hawk.game.protocol.StarsPlaneLocalV1.*;

/** Immutable, versioned SLF transition planner. A successful plan is NOT a committed purchase.
 * The storage adapter must atomically commit item deductions and after.toByteArray(), then publish.
 * No Hawk async item/entity mutation is performed by this class.
 */
public final class StarsPlaneState {
    public static final int VERSION=1, MAX_RECEIPTS=64, MAX_BYTES=65536;
    private final StarsPlaneRules rules;
    public StarsPlaneState(StarsPlaneRules rules){this.rules=Objects.requireNonNull(rules);}
    public static final class Transition {
        public final Result result;
        public final StoredState after;
        public final List<StarsPlaneRules.Cost> costs;
        public final boolean changed;
        private Transition(Result result,StoredState after,List<StarsPlaneRules.Cost> costs,boolean changed){
            this.result=result;this.after=after;this.costs=costs;this.changed=changed;
        }
    }
    private static void need(boolean v){if(!v)throw new IllegalArgumentException("invalid local star-plane state");}
    private static boolean id(String value){return value!=null&&value.matches("[A-Za-z0-9_-]{1,64}");}
    private static boolean name(String value,boolean emptyAllowed){
        if(value==null||(!emptyAllowed&&value.isEmpty())||!value.equals(value.trim())||value.codePointCount(0,value.length())>12||value.getBytes(StandardCharsets.UTF_8).length>48)return false;
        for(int i=0;i<value.length();){int c=value.codePointAt(i);if(Character.isISOControl(c)||c>=0xD800&&c<=0xDFFF)return false;i+=Character.charCount(c);}
        return true;
    }
    private static StarsPlaneRules.Fighter value(Fighter f){return new StarsPlaneRules.Fighter(f.getCfgId(),f.getLevel(),f.getStarLevel(),f.getStepLevel());}
    public StoredState initial(){
        State.Builder s=State.newBuilder().setSchemaVersion(VERSION).setRevision(0).setAirportLevel(1).setCurrentPlan(1);
        for(int i=1;i<=rules.planCount();i++)s.addPlans(Plan.newBuilder().setId(i).setName("").addFighterIds(0).addFighterIds(0).addFighterIds(0));
        return StoredState.newBuilder().setSchemaVersion(VERSION).setState(s).build();
    }
    /** Empty bytes represent a pre-feature account. Corrupt/future state is never reset to empty. */
    public StoredState decode(byte[] bytes){
        if(bytes==null||bytes.length==0)return initial();need(bytes.length<=MAX_BYTES);
        try{StoredState s=StoredState.parseFrom(bytes);validate(s);return s;}
        catch(com.google.protobuf.InvalidProtocolBufferException e){throw new IllegalArgumentException("invalid SLF persistence envelope",e);}
    }
    public void validate(StoredState stored){
        need(stored!=null&&stored.isInitialized()&&stored.getSchemaVersion()==VERSION&&stored.getUnknownFields().asMap().isEmpty());
        State s=stored.getState();need(s.getUnknownFields().asMap().isEmpty()&&s.getSchemaVersion()==VERSION&&s.getRevision()>=0&&s.getCurrentPlan()>=1&&s.getCurrentPlan()<=rules.planCount());
        rules.airport(s.getAirportLevel());need(s.getFightersCount()<=256&&s.getPlansCount()==rules.planCount());
        List<StarsPlaneRules.Fighter> owned=new ArrayList<>();
        for(Fighter f:s.getFightersList()){need(f.getUnknownFields().asMap().isEmpty());owned.add(value(f));}
        rules.ownedAttributes(owned);
        for(int i=0;i<s.getPlansCount();i++){
            Plan p=s.getPlans(i);need(p.getUnknownFields().asMap().isEmpty()&&p.getId()==i+1&&name(p.getName(),true)&&p.getNameBytes().isValidUtf8());
            int[] slots=new int[p.getFighterIdsCount()];for(int j=0;j<slots.length;j++)slots[j]=p.getFighterIds(j);rules.validatePlan(s.getAirportLevel(),slots,owned);
        }
        need(stored.getReceiptsCount()==Math.min(s.getRevision(),MAX_RECEIPTS));
        Set<String> requests=new HashSet<>();int previous=s.getRevision()-stored.getReceiptsCount();
        for(Receipt r:stored.getReceiptsList()){
            need(r.getUnknownFields().asMap().isEmpty()&&id(r.getRequestId())&&requests.add(r.getRequestId())&&r.getCommandSha256().size()==32);
            need(r.getRevision()==previous+1&&r.getRevision()<=s.getRevision());previous=r.getRevision();
        }
        need(previous==s.getRevision());need(stored.getSerializedSize()<=MAX_BYTES);
    }
    private static boolean valid(Command c){
        if(c==null||!c.isInitialized()||c.getSchemaVersion()!=VERSION||!c.getUnknownFields().asMap().isEmpty()||!id(c.getRequestId())||c.getExpectedRevision()<0)return false;
        // Inspect text before protobuf's size/serialization cache can normalize bad surrogates.
        if(c.hasPlanName()&&(!name(c.getPlanName(),false)||!c.getPlanNameBytes().isValidUtf8()))return false;
        if(c.getSerializedSize()>1024)return false;
        boolean fighter=c.hasFighterId(),plan=c.hasPlanId(),slots=c.getFighterIdsCount()!=0,named=c.hasPlanName();
        switch(c.getOperation()){
        case AIRPORT_UPGRADE:return !fighter&&!plan&&!slots&&!named;
        case FIGHTER_UNLOCK:case FIGHTER_UPGRADE:case FIGHTER_STAR_UP:return fighter&&c.getFighterId()>0&&!plan&&!slots&&!named;
        case PLAN_SET:return !fighter&&plan&&c.getPlanId()>0&&c.getFighterIdsCount()==3&&!named;
        case PLAN_SWITCH:return !fighter&&plan&&c.getPlanId()>0&&!slots&&!named;
        case PLAN_RENAME:return !fighter&&plan&&c.getPlanId()>0&&!slots&&named&&name(c.getPlanName(),false);
        default:return false;
        }
    }
    private static ByteString digest(Command c){
        try{return ByteString.copyFrom(MessageDigest.getInstance("SHA-256").digest(c.toByteArray()));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static Transition reject(Result result,StoredState current){return new Transition(result,current,Collections.emptyList(),false);}
    private static int fighterIndex(State s,int id){for(int i=0;i<s.getFightersCount();i++)if(s.getFighters(i).getCfgId()==id)return i;return -1;}
    public Transition plan(StoredState current,Command command,int baseLevel){
        validate(current);if(!valid(command))return reject(Result.INVALID_REQUEST,current);
        ByteString hash=digest(command);
        for(Receipt r:current.getReceiptsList())if(r.getRequestId().equals(command.getRequestId()))
            return reject(r.getCommandSha256().equals(hash)?Result.OK:Result.REQUEST_CONFLICT,current);
        State s=current.getState();
        if(command.getExpectedRevision()!=s.getRevision())return reject(Result.REVISION_CONFLICT,current);
        if(!rules.baseUnlocked(baseLevel))return reject(Result.REQUIREMENT_NOT_MET,current);
        if(s.getRevision()==Integer.MAX_VALUE)return reject(Result.STORAGE_UNAVAILABLE,current);
        State.Builder next=s.toBuilder();List<StarsPlaneRules.Cost> costs=Collections.emptyList();
        try{
            int index=fighterIndex(s,command.getFighterId());
            switch(command.getOperation()){
            case AIRPORT_UPGRADE:
                costs=rules.airportCost(s.getAirportLevel());next.setAirportLevel(s.getAirportLevel()+1);break;
            case FIGHTER_UNLOCK:
                need(index<0);costs=rules.unlockCost(command.getFighterId());
                next.addFighters(Fighter.newBuilder().setCfgId(command.getFighterId()).setLevel(1).setStarLevel(0).setStepLevel(0));break;
            case FIGHTER_UPGRADE:{
                need(index>=0);Fighter f=s.getFighters(index);costs=rules.levelCost(f.getCfgId(),f.getLevel());
                next.setFighters(index,f.toBuilder().setLevel(f.getLevel()+1));break;
            }
            case FIGHTER_STAR_UP:{
                need(index>=0);Fighter f=s.getFighters(index);StarsPlaneRules.Stats stats=rules.fighter(value(f));
                costs=rules.starCost(f.getCfgId(),f.getStarLevel(),f.getStepLevel());
                next.setFighters(index,f.toBuilder().setStarLevel(stats.nextStar).setStepLevel(stats.nextStage));break;
            }
            case PLAN_SET:{
                need(command.getPlanId()<=rules.planCount());Plan.Builder p=s.getPlans(command.getPlanId()-1).toBuilder().clearFighterIds();
                p.addAllFighterIds(command.getFighterIdsList());next.setPlans(command.getPlanId()-1,p);break;
            }
            case PLAN_SWITCH:need(command.getPlanId()<=rules.planCount());next.setCurrentPlan(command.getPlanId());break;
            case PLAN_RENAME:
                need(command.getPlanId()<=rules.planCount());next.setPlans(command.getPlanId()-1,s.getPlans(command.getPlanId()-1).toBuilder().setName(command.getPlanName()));break;
            default:return reject(Result.INVALID_REQUEST,current);
            }
            next.setRevision(s.getRevision()+1);
            StoredState.Builder after=current.toBuilder().setState(next).clearReceipts();
            int start=Math.max(0,current.getReceiptsCount()-MAX_RECEIPTS+1);
            for(int i=start;i<current.getReceiptsCount();i++)after.addReceipts(current.getReceipts(i));
            after.addReceipts(Receipt.newBuilder().setRequestId(command.getRequestId()).setCommandSha256(hash).setRevision(next.getRevision()));
            StoredState result=after.build();validate(result);
            return new Transition(Result.OK,result,costs,true);
        }catch(IllegalArgumentException e){return reject(Result.REQUIREMENT_NOT_MET,current);}
    }
}
