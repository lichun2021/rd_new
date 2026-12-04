package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.util.*;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralData.*;
/** Pure complete-path planner. Durable receipt replay and fence admission are store duties. */
public final class GeneralPlanner {
    private GeneralPlanner() {
    }
    private static PlanningResult fail(PlanStatus s) {
        return new PlanningResult(s,null);
    }
    public static PlanningResult plan(GeneralSnapshot state,Command command,FrozenCatalog catalog,PreparedView prepared,List<ItemStack> stacks) {
        Objects.requireNonNull(state);
        Objects.requireNonNull(command);
        Objects.requireNonNull(catalog);
        Objects.requireNonNull(prepared);
        Objects.requireNonNull(stacks);
        try {
            return checked(state,command,catalog,prepared,GeneralData.list(stacks));
        }
        catch(ArithmeticException e) {
            return fail(PlanStatus.INVALID);
        }
        catch(IllegalArgumentException e) {
            return fail(PlanStatus.INVALID);
        }
    }
    private static PlanningResult checked(GeneralSnapshot state,Command c,FrozenCatalog catalog,PreparedView p,List<ItemStack> stacks) {
        if(catalog.rows.size()!=8*5*101)return fail(PlanStatus.INVALID);
        if(!p.player.equals(c.player)||!Arrays.equals(p.commandHash(),GeneralSqlContract.commandHash(c))||!Arrays.equals(p.catalogHash(),catalog.hash())||!Arrays.equals(p.membershipHash(),GeneralSqlContract.itemMembershipHash(stacks)))return fail(PlanStatus.INVALID);
        Map<Integer,Long> balances=new TreeMap<Integer,Long>();
        for(ItemStack i:stacks) {
            if(!i.player.equals(c.player))return fail(PlanStatus.INVALID);
            if(!i.invalid)balances.put(i.itemId,Math.addExact(balances.getOrDefault(i.itemId,0L),(long)i.count));
        }
        SoldierSnapshot old=state.soldier(c.soldierType);
        CommandIdentity id=c.identity;
        if(old.revision==Long.MAX_VALUE||state.sequence==Long.MAX_VALUE)return fail(PlanStatus.INVALID);
        if(old.revision!=id.expectedRevision)return fail(PlanStatus.CONFLICT);
        CatalogRow zero=catalog.row(c.soldierType,1,0);
        if(zero==null)return fail(PlanStatus.INVALID);
        BuildingRule required=catalog.building(zero.frontBuild);
        if(required==null)return fail(PlanStatus.INVALID);
        Prerequisites r=p.prerequisites;
        boolean prerequisite=r.soldierType==c.soldierType&&!r.inDungeon&&r.colonelUnlocked&&r.colonelRank>=zero.frontRank&&r.buildingType==required.buildType&&r.buildingCfgId>=required.cfgId;
        SortedMap<Integer,Long> costs=new TreeMap<Integer,Long>();
        int[] levels=old.levels();
        boolean unlocked=old.unlocked;
        if(id.action==Action.UNLOCK) {
            if(!prerequisite)return fail(PlanStatus.PRECONDITION);
            if(unlocked)return fail(PlanStatus.CONFLICT);
            unlocked=true;
        }
        else {
            if(!unlocked)return fail(PlanStatus.LOCKED);
            if(!prerequisite)return fail(PlanStatus.PRECONDITION);
            int group=0;
            for(int g=1;g<=5;g++)if(GeneralSqlContract.cfgId(c.soldierType,g,old.level(g))==id.currentCfgId)group=g;
            if(group==0)return fail(PlanStatus.CONFLICT);
            int level=old.level(group);
            if(level==100||level+id.count>100)return fail(PlanStatus.MAX);
            for(int g=1;g<group;g++)if(old.level(g)!=100)return fail(PlanStatus.ORDER);
            for(int l=level+1;l<=level+id.count;l++) {
                CatalogRow row=catalog.row(c.soldierType,group,l);
                if(row==null)return fail(PlanStatus.INVALID);
                for(Map.Entry<Integer,Long> e:row.costs.entrySet())costs.put(e.getKey(),Math.addExact(costs.getOrDefault(e.getKey(),0L),e.getValue()));
            }
            levels[group-1]=level+id.count;
        }
        // The complete path and checked aggregate costs precede every allocation and after-image.
        for(Map.Entry<Integer,Long> e:costs.entrySet())if(balances.getOrDefault(e.getKey(),0L)<e.getValue())return fail(PlanStatus.BALANCE);
        List<ItemStack> ordered=new ArrayList<ItemStack>(stacks);
        ordered.sort((a,b)-> {
            int n=Integer.compare(a.count,b.count);
            return n!=0?n:GeneralSqlContract.compareUtf8(a.id,b.id);
        });
        Map<Integer,Long> remaining=new TreeMap<Integer,Long>(costs);
        List<ItemDelta>deltas=new ArrayList<ItemDelta>();
        Map<String,ItemStack> after=new HashMap<String,ItemStack>();
        for(ItemStack i:ordered) {
            long needed=remaining.getOrDefault(i.itemId,0L);
            if(i.invalid||i.count==0||needed==0)continue;
            int debit=(int)Math.min((long)i.count,needed);
            if(p.writeTime<i.updateTime)return fail(PlanStatus.INVALID);
            ItemStack next=new ItemStack(i.id,i.player,i.itemId,i.count-debit,i.isNew,i.createTime,p.writeTime,i.invalid);
            deltas.add(new ItemDelta(i,next));
            after.put(i.id,next);
            remaining.put(i.itemId,needed-debit);
        }
        List<ItemStack> all=new ArrayList<ItemStack>();
        for(ItemStack i:stacks)all.add(after.getOrDefault(i.id,i));
        List<SoldierSnapshot> soldiers=new ArrayList<SoldierSnapshot>(state.soldiers);
        soldiers.set(c.soldierType-1,new SoldierSnapshot(c.soldierType,unlocked,levels,Math.addExact(old.revision,1)));
        GeneralSnapshot next=new GeneralSnapshot(Math.addExact(state.sequence,1),soldiers);
        ResultEnvelope envelope=new ResultEnvelope(c,next,all,catalog.hash());
        return new PlanningResult(PlanStatus.OK,new Plan(next,costs,deltas,envelope));
    }
}
