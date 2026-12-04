package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;
/** Detached immutable contract. No actor, entity, configuration singleton or persistence bootstrap. */
public final class GeneralData {
    private GeneralData() {
    }
    public interface ConnectionFactory {
        Connection open() throws SQLException;
    }
    public enum Action {
        UNLOCK, UPGRADE
    }
    public enum SourceKind {
        NULL, EMPTY, JSON
    }
    public enum TableCode {
        ACCOUNT_CONTEXT, BUILDING, ITEM, ITEM_NAMESPACE, SCHOOL
    }
    public enum Lifecycle {
        ACTIVE, TOMBSTONE
    }
    public enum PlanStatus {
        OK, CONFLICT, PRECONDITION, ORDER, BALANCE, MAX, INVALID, LOCKED
    }
    public enum MigrationStatus {
        MIGRATED, ALREADY_MIGRATED, REJECTED, CANONICAL_CORRUPT, UNKNOWN
    }
    public enum LoadStatus {
        LOADED, NOT_MIGRATED, CANONICAL_CORRUPT, UNKNOWN
    }
    public enum CommitStatus {
        COMMITTED, REPLAY, LEGACY_DUPLICATE, REJECTED, UNKNOWN
    }
    public enum RecoveryStatus {
        COMMITTED, LEGACY_DUPLICATE, UNCOMMITTED, CONFLICT, UNKNOWN
    }
    static void require(boolean valid,String field) {
        if(!valid) throw new IllegalArgumentException(field);
    }
    static long nonnegative(long n,String field) {
        require(n>=0,field);
        return n;
    }
    static int soldier(int s) {
        require(s>=1&&s<=8,"soldierType");
        return s;
    }
    static String identity(String s) {
        Objects.requireNonNull(s,"identity");
        require(s.codePointCount(0,s.length())>=1&&s.codePointCount(0,s.length())<=64,"identity length");
        GeneralSqlContract.utf8(s);
        return s;
    }
    static byte[] hash(byte[] b) {
        require(b!=null&&b.length==32,"SHA-256 length");
        return b.clone();
    }
    static <T> List<T> list(Collection<T> values) {
        Objects.requireNonNull(values,"collection");
        ArrayList<T> r=new ArrayList<T>(values);
        for(T v:r) Objects.requireNonNull(v,"collection element");
        return Collections.unmodifiableList(r);
    }
    static <T> SortedMap<Integer,T> map(Map<Integer,T> values) {
        TreeMap<Integer,T> r=new TreeMap<Integer,T>();
        for(Map.Entry<Integer,T> e:values.entrySet())r.put(Objects.requireNonNull(e.getKey()),Objects.requireNonNull(e.getValue()));
        return Collections.unmodifiableSortedMap(r);
    }

    public static final class PlayerKey {
        public final String value;
        public PlayerKey(String value) {
            this.value=identity(value);
        }
        public byte[] bytes() {
            return GeneralSqlContract.utf8(value);
        }
        @Override public boolean equals(Object o) {
            return o instanceof PlayerKey&&value.equals(((PlayerKey)o).value);
        }
        @Override public int hashCode() {
            return value.hashCode();
        }
        @Override public String toString() {
            return value;
        }
    }

    public static final class RequestKey {
        public final PlayerKey player;
        public final int soldierType;
        private final byte[] requestId;
        public RequestKey(PlayerKey player,int soldierType,String requestId) {
            this.player=Objects.requireNonNull(player);
            this.soldierType=soldier(soldierType);
            this.requestId=GeneralSqlContract.requestBytes(requestId);
        }
        public byte[] requestId() {
            return requestId.clone();
        }
        public String requestText() {
            return new String(requestId,java.nio.charset.StandardCharsets.US_ASCII);
        }
        @Override public boolean equals(Object o) {
            if(!(o instanceof RequestKey))return false;
            RequestKey r=(RequestKey)o;
            return player.equals(r.player)&&soldierType==r.soldierType&&Arrays.equals(requestId,r.requestId);
        }
        @Override public int hashCode() {
            return 31*(31*player.hashCode()+soldierType)+Arrays.hashCode(requestId);
        }
    }

    public static final class CommandIdentity {
        public final Action action;
        public final long expectedRevision;
        public final int currentCfgId,count;
        public CommandIdentity(Action action,long expectedRevision,int currentCfgId,int count) {
            this.action=Objects.requireNonNull(action);
            this.expectedRevision=nonnegative(expectedRevision,"expectedRevision");
            require(action==Action.UNLOCK ? currentCfgId==0&&count==0 : currentCfgId>0&&count>=1&&count<=100,"command payload");
            this.currentCfgId=currentCfgId;
            this.count=count;
        }
        public String fingerprint() {
            return action==Action.UNLOCK?"U:"+expectedRevision:"P:"+expectedRevision+":"+currentCfgId+":"+count;
        }
        @Override public boolean equals(Object o) {
            if(!(o instanceof CommandIdentity))return false;
            CommandIdentity c=(CommandIdentity)o;
            return action==c.action&&expectedRevision==c.expectedRevision&&currentCfgId==c.currentCfgId&&count==c.count;
        }
        @Override public int hashCode() {
            return Objects.hash(action,expectedRevision,currentCfgId,count);
        }
    }

    public static final class Command {
        public final PlayerKey player;
        public final int soldierType;
        public final RequestKey key;
        public final CommandIdentity identity;
        public Command(PlayerKey player,int soldierType,String requestId,CommandIdentity identity) {
            key=new RequestKey(player,soldierType,requestId);
            this.player=key.player;
            this.soldierType=key.soldierType;
            this.identity=Objects.requireNonNull(identity);
        }
    }

    public static final class SoldierSnapshot {
        public final int soldierType;
        public final boolean unlocked;
        public final long revision;
        private final int[] levels;
        public SoldierSnapshot(int soldierType,boolean unlocked,int[] levels,long revision) {
            this.soldierType=soldier(soldierType);
            this.unlocked=unlocked;
            this.revision=nonnegative(revision,"revision");
            require(levels!=null&&levels.length==5,"five levels");
            this.levels=levels.clone();
            boolean incomplete=false;
            for(int level:this.levels) {
                require(level>=0&&level<=100&&(!incomplete||level==0)&&(unlocked||level==0),"progression");
                if(level<100)incomplete=true;
            }
        }
        public int[] levels() {
            return levels.clone();
        }
        public int level(int group) {
            require(group>=1&&group<=5,"group");
            return levels[group-1];
        }
    }

    public static final class GeneralSnapshot {
        public final long sequence;
        public final List<SoldierSnapshot> soldiers;
        public GeneralSnapshot(long sequence,Collection<SoldierSnapshot> soldiers) {
            this.sequence=nonnegative(sequence,"sequence");
            TreeMap<Integer,SoldierSnapshot> m=new TreeMap<Integer,SoldierSnapshot>();
            for(SoldierSnapshot s:list(soldiers))require(m.put(s.soldierType,s)==null,"duplicate soldier");
            require(m.size()==8,"eight soldiers");
            this.soldiers=list(m.values());
        }
        public SoldierSnapshot soldier(int s) {
            return soldiers.get(GeneralData.soldier(s)-1);
        }
    }

    public static final class ImportedReceipt {
        public final int soldierType;
        public final CommandIdentity identity;
        public final long resultRevision;
        private final byte[] requestId,fingerprint;
        public ImportedReceipt(int soldierType,String requestId,String fingerprint,CommandIdentity identity) {
            this.soldierType=soldier(soldierType);
            this.requestId=GeneralSqlContract.requestBytes(requestId);
            this.fingerprint=GeneralSqlContract.utf8(Objects.requireNonNull(fingerprint));
            this.identity=Objects.requireNonNull(identity);
            require(GeneralLegacyCodec.receiptIdentity(soldierType,fingerprint).equals(identity),"receipt identity mismatch");
            require(identity.expectedRevision<Long.MAX_VALUE,"receipt revision overflow");
            this.resultRevision=identity.expectedRevision+1;
        }
        public byte[] requestId() {
            return requestId.clone();
        }
        public byte[] fingerprint() {
            return fingerprint.clone();
        }
    }

    public static final class MigrationBundle {
        public final GeneralSnapshot snapshot;
        public final SourceKind sourceKind;
        public final List<ImportedReceipt> receipts;
        private final byte[] rawSource,sourceHash;
        public MigrationBundle(GeneralSnapshot snapshot,SourceKind kind,byte[] raw,Collection<ImportedReceipt> receipts) {
            this.snapshot=Objects.requireNonNull(snapshot);
            sourceKind=Objects.requireNonNull(kind);
            rawSource=Objects.requireNonNull(raw).clone();
            require(raw.length<=GeneralSqlContract.MAX_LEGACY_BYTES,"legacy budget");
            this.receipts=list(receipts);
            sourceHash=GeneralSqlContract.sourceHash(kind,rawSource);
        }
        public byte[] rawSource() {
            return rawSource.clone();
        }
        public byte[] sourceHash() {
            return sourceHash.clone();
        }
    }

    public static final class BuildingRule {
        public final int cfgId,buildType,honor;
        public BuildingRule(int cfgId,int buildType,int honor) {
            require(cfgId>0&&buildType>0&&honor>=0,"building rule");
            this.cfgId=cfgId;
            this.buildType=buildType;
            this.honor=honor;
        }
    }

    public static final class CatalogRow {
        public final int id,soldierType,group,level,frontStage,postStage,frontBuild,frontRank,baseAtk,baseHp,power;
        public final SortedMap<Integer,Long> costs;
        public final SortedMap<Integer,Integer> effects;
        public CatalogRow(int id,int soldierType,int group,int level,int frontStage,int postStage,int frontBuild,int frontRank,Map<Integer,Long> costs,Map<Integer,Integer> effects,int baseAtk,int baseHp,int power) {
            this.soldierType=soldier(soldierType);
            require(group>=1&&group<=5&&level>=0&&level<=100,"catalog group/level");
            require(id==GeneralSqlContract.cfgId(soldierType,group,level)&&frontStage==(level==0?0:id-1)&&postStage==(level==100?0:id+1),"catalog identity/path");
            require(frontBuild>0&&frontRank==5&&baseAtk>=0&&baseHp>=0&&power>=0,"catalog prerequisites/stats");
            this.costs=map(costs);
            this.effects=map(effects);
            for(Map.Entry<Integer,Long> e:this.costs.entrySet())require(GeneralSqlContract.material(e.getKey())&&e.getValue()>0,"catalog cost");
            for(Map.Entry<Integer,Integer> e:this.effects.entrySet())require(e.getKey()>0&&e.getValue()>=0,"catalog effect");
            require(level==0 ? this.costs.isEmpty()&&this.effects.isEmpty()&&baseAtk==0&&baseHp==0&&power==0 : !this.costs.isEmpty(),"catalog zero/cost");
            require(level>96||baseAtk==0&&baseHp==0,"catalog base attribute boundary");
            this.id=id;
            this.group=group;
            this.level=level;
            this.frontStage=frontStage;
            this.postStage=postStage;
            this.frontBuild=frontBuild;
            this.frontRank=frontRank;
            this.baseAtk=baseAtk;
            this.baseHp=baseHp;
            this.power=power;
        }
    }

    public static final class MilitaryChipRule {
        public final int cfgId,soldierType,postStage;
        public MilitaryChipRule(int cfgId,int soldierType,int postStage) {
            require(cfgId>0&&postStage>=0,"military chip rule");
            this.cfgId=cfgId;
            this.soldierType=soldier(soldierType);
            this.postStage=postStage;
        }
    }

    public static final class FrozenCatalog {
        public final List<CatalogRow> rows;
        public final List<BuildingRule> buildings;
        private final Map<Integer,CatalogRow> byId;
        private final Map<Integer,BuildingRule> byBuilding;
        public final List<MilitaryChipRule> militaryChips;
        public final int sourceProofVersion;
        private final Map<Integer,MilitaryChipRule> byChip;
        private final byte[] hash;
        public FrozenCatalog(Collection<CatalogRow> rows,Collection<BuildingRule> buildings) {
            this(rows,buildings,Collections.<MilitaryChipRule>emptyList(),1);
        }
        public FrozenCatalog(Collection<CatalogRow> rows,Collection<BuildingRule> buildings,Collection<MilitaryChipRule> chips) {
            this(rows,buildings,chips,2);
        }
        private FrozenCatalog(Collection<CatalogRow> rows,Collection<BuildingRule> buildings,Collection<MilitaryChipRule> chips,int version) {
            TreeMap<Integer,MilitaryChipRule> cm=new TreeMap<Integer,MilitaryChipRule>();
            for(MilitaryChipRule c:list(chips))require(cm.put(c.cfgId,c)==null,"duplicate military chip");
            for(MilitaryChipRule c:cm.values())if(c.postStage!=0)require(cm.containsKey(c.postStage)&&cm.get(c.postStage).soldierType==c.soldierType,"military successor");
            militaryChips=list(cm.values());
            byChip=Collections.unmodifiableMap(cm);
            sourceProofVersion=version;
            TreeMap<Integer,CatalogRow> m=new TreeMap<Integer,CatalogRow>();
            TreeMap<Integer,BuildingRule>b=new TreeMap<Integer,BuildingRule>();
            for(BuildingRule r:list(buildings))require(b.put(r.cfgId,r)==null,"duplicate building cfg");
            for(CatalogRow r:list(rows)) {
                require(m.put(r.id,r)==null,"duplicate catalog cfg");
                BuildingRule br=b.get(r.frontBuild);
                require(br!=null&&br.honor>=12,"missing prerequisite mapping");
            }
            this.rows=list(m.values());
            this.buildings=list(b.values());
            byId=Collections.unmodifiableMap(m);
            byBuilding=Collections.unmodifiableMap(b);
            hash=GeneralSqlContract.catalogHash(this);
        }
        public CatalogRow row(int s,int g,int l) {
            return byId.get(GeneralSqlContract.cfgId(s,g,l));
        }
        public MilitaryChipRule militaryChip(int id) {
            return byChip.get(id);
        }
        public BuildingRule building(int id) {
            return byBuilding.get(id);
        }
        public byte[] hash() {
            return hash.clone();
        }
    }

    public static final class RowToken {
        public final TableCode table;
        public final String rowKey,incarnation,owner,activePreparation;
        public final long epoch,sequence,minEpoch,minSequence;
        public final Lifecycle lifecycle;
        private final byte[] imageHash;
        public RowToken(TableCode table,String rowKey,String incarnation,String owner,long epoch,long sequence,long minEpoch,long minSequence,Lifecycle lifecycle,String activePreparation,byte[] imageHash) {
            this.table=Objects.requireNonNull(table);
            this.rowKey=identity(rowKey);
            this.incarnation=identity(incarnation);
            this.owner=identity(owner);
            this.activePreparation=identity(activePreparation);
            this.epoch=nonnegative(epoch,"epoch");
            this.sequence=nonnegative(sequence,"token sequence");
            this.minEpoch=nonnegative(minEpoch,"min epoch");
            this.minSequence=nonnegative(minSequence,"min sequence");
            require(epoch>=minEpoch&&sequence>=minSequence,"token below watermark");
            this.lifecycle=Objects.requireNonNull(lifecycle);
            this.imageHash=hash(imageHash);
        }
        public byte[] imageHash() {
            return imageHash.clone();
        }
    }

    public static final class SourceImage {
        public final RowToken token;
        private final byte[] image;
        public SourceImage(RowToken token,byte[] image) {
            this.token=Objects.requireNonNull(token);
            this.image=Objects.requireNonNull(image).clone();
            require(Arrays.equals(token.imageHash(),GeneralSqlContract.sha256(this.image)),"source image/token hash");
        }
        public byte[] image() {
            return image.clone();
        }
    }

    public static final class Prerequisites {
        public final int soldierType,colonelRank,buildingType,buildingCfgId;
        public final boolean inDungeon,colonelUnlocked;
        public final String buildingRowId;
        public final List<SourceImage> sources;
        public Prerequisites(int soldierType,boolean inDungeon,boolean colonelUnlocked,int colonelRank,String buildingRowId,int buildingType,int buildingCfgId,Collection<SourceImage> sources) {
            this.soldierType=soldier(soldierType);
            require(colonelRank>=0&&buildingType>=0&&buildingCfgId>=0,"prerequisite ranges");
            this.inDungeon=inDungeon;
            this.colonelUnlocked=colonelUnlocked;
            this.colonelRank=colonelRank;
            this.buildingRowId=identity(buildingRowId);
            this.buildingType=buildingType;
            this.buildingCfgId=buildingCfgId;
            this.sources=list(sources);
        }
    }

    public static final class PreparedHandle {
        public final String id;
        private final byte[] payloadHash;
        public PreparedHandle(String id,byte[] payloadHash) {
            this.id=identity(id);
            this.payloadHash=hash(payloadHash);
        }
        public byte[] payloadHash() {
            return payloadHash.clone();
        }
    }

    public static final class PreparedView {
        public final String id;
        public final PlayerKey player;
        public final Prerequisites prerequisites;
        public final RowToken namespace;
        public final List<RowToken> itemTokens;
        public final long writeTime;
        private final byte[] commandHash,catalogHash,membershipHash;
        public PreparedView(String id,PlayerKey player,byte[] commandHash,byte[] catalogHash,Prerequisites prerequisites,RowToken namespace,Collection<RowToken> itemTokens,byte[] membershipHash,long writeTime) {
            this.id=identity(id);
            this.player=Objects.requireNonNull(player);
            this.commandHash=hash(commandHash);
            this.catalogHash=hash(catalogHash);
            this.prerequisites=Objects.requireNonNull(prerequisites);
            this.namespace=Objects.requireNonNull(namespace);
            require(namespace.table==TableCode.ITEM_NAMESPACE,"namespace token");
            this.itemTokens=list(itemTokens);
            for(RowToken t:this.itemTokens)require(t.table==TableCode.ITEM,"item token");
            this.membershipHash=hash(membershipHash);
            this.writeTime=nonnegative(writeTime,"writeTime");
        }
        public byte[] commandHash() {
            return commandHash.clone();
        }
        public byte[] catalogHash() {
            return catalogHash.clone();
        }
        public byte[] membershipHash() {
            return membershipHash.clone();
        }
    }

    public static final class ItemStack {
        public final String id;
        public final PlayerKey player;
        public final int itemId,count;
        public final boolean isNew,invalid;
        public final long createTime,updateTime;
        public ItemStack(String id,PlayerKey player,int itemId,int count,boolean isNew,long createTime,long updateTime,boolean invalid) {
            this.id=identity(id);
            this.player=Objects.requireNonNull(player);
            require(GeneralSqlContract.material(itemId)&&count>=0,"item id/count");
            this.itemId=itemId;
            this.count=count;
            this.isNew=isNew;
            this.createTime=nonnegative(createTime,"createTime");
            this.updateTime=nonnegative(updateTime,"updateTime");
            this.invalid=invalid;
        }
    }

    public static final class ItemDelta {
        public final ItemStack before,after;
        public ItemDelta(ItemStack before,ItemStack after) {
            this.before=Objects.requireNonNull(before);
            this.after=Objects.requireNonNull(after);
            require(before.id.equals(after.id)&&before.player.equals(after.player)&&before.itemId==after.itemId&&before.isNew==after.isNew&&before.createTime==after.createTime&&before.invalid==after.invalid&&!before.invalid&&after.count<before.count,"item debit delta");
        }
    }

    public static final class ResultEnvelope {
        public final Command command;
        public final GeneralSnapshot snapshot;
        public final List<ItemStack> items;
        private final byte[] catalogHash;
        public ResultEnvelope(Command command,GeneralSnapshot snapshot,Collection<ItemStack> items,byte[] catalogHash) {
            this.command=Objects.requireNonNull(command);
            this.snapshot=Objects.requireNonNull(snapshot);
            ArrayList<ItemStack> a=new ArrayList<ItemStack>(list(items));
            a.sort((x,y)->GeneralSqlContract.compareUtf8(x.id,y.id));
            Set<String> ids=new HashSet<String>();
            for(ItemStack i:a)require(i.player.equals(command.player)&&ids.add(i.id),"envelope membership");
            this.items=list(a);
            this.catalogHash=hash(catalogHash);
        }
        public byte[] catalogHash() {
            return catalogHash.clone();
        }
    }

    public static final class Plan {
        public final GeneralSnapshot next;
        public final SortedMap<Integer,Long> costs;
        public final List<ItemDelta> deltas;
        public final ResultEnvelope envelope;
        public Plan(GeneralSnapshot next,Map<Integer,Long> costs,Collection<ItemDelta> deltas,ResultEnvelope envelope) {
            this.next=Objects.requireNonNull(next);
            this.costs=map(costs);
            this.deltas=list(deltas);
            this.envelope=Objects.requireNonNull(envelope);
        }
    }

    public static final class PlanningResult {
        public final PlanStatus status;
        public final Plan plan;
        public PlanningResult(PlanStatus status,Plan plan) {
            this.status=Objects.requireNonNull(status);
            require((status==PlanStatus.OK)==(plan!=null),"plan outcome");
            this.plan=plan;
        }
    }

    public static final class MigrationInput {
        public final PlayerKey player;
        public final String operationId;
        public final SourceKind sourceKind;
        public final RowToken sourceToken;
        public final PreparedHandle prepared;
        private final byte[] source,sourceHash;
        public MigrationInput(PlayerKey player,String operationId,SourceKind sourceKind,byte[] source,byte[] sourceHash,RowToken sourceToken,PreparedHandle prepared) {
            this.player=Objects.requireNonNull(player);
            this.operationId=identity(operationId);
            this.sourceKind=Objects.requireNonNull(sourceKind);
            this.source=Objects.requireNonNull(source).clone();
            this.sourceHash=hash(sourceHash);
            this.sourceToken=Objects.requireNonNull(sourceToken);
            this.prepared=Objects.requireNonNull(prepared);
            require(source.length<=GeneralSqlContract.MAX_LEGACY_BYTES&&Arrays.equals(this.sourceHash,GeneralSqlContract.sourceHash(sourceKind,this.source)),"migration source/hash");
        }
        public byte[] source() {
            return source.clone();
        }
        public byte[] sourceHash() {
            return sourceHash.clone();
        }
    }

    public static final class MigrationOutcome {
        public final MigrationStatus status;
        public final String operationId,detail;
        public final GeneralSnapshot snapshot;
        public MigrationOutcome(MigrationStatus status,String operationId,GeneralSnapshot snapshot,String detail) {
            this.status=Objects.requireNonNull(status);
            this.operationId=operationId;
            this.snapshot=snapshot;
            this.detail=Objects.requireNonNull(detail);
        }
    }

    public static final class LoadOutcome {
        public final LoadStatus status;
        public final GeneralSnapshot snapshot;
        public final String detail;
        public LoadOutcome(LoadStatus status,GeneralSnapshot snapshot,String detail) {
            this.status=Objects.requireNonNull(status);
            this.snapshot=snapshot;
            this.detail=Objects.requireNonNull(detail);
        }
    }

    public static final class CommitOutcome {
        public final CommitStatus status;
        public final ResultEnvelope envelope;
        public final GeneralSnapshot current;
        public final String detail;
        public CommitOutcome(CommitStatus status,ResultEnvelope envelope,GeneralSnapshot current,String detail) {
            this.status=Objects.requireNonNull(status);
            this.envelope=envelope;
            this.current=current;
            this.detail=Objects.requireNonNull(detail);
        }
    }

    public static final class RecoveryOutcome {
        public final RecoveryStatus status;
        public final ResultEnvelope envelope;
        public final GeneralSnapshot current;
        public final String detail;
        public RecoveryOutcome(RecoveryStatus status,ResultEnvelope envelope,GeneralSnapshot current,String detail) {
            this.status=Objects.requireNonNull(status);
            this.envelope=envelope;
            this.current=current;
            this.detail=Objects.requireNonNull(detail);
        }
    }
}
