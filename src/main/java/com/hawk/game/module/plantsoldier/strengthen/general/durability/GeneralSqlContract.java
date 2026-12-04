package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.security.*;
import java.util.*;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralData.*;
/** Fixed, versioned encodings. Binary fields are big-endian, length prefixed and domain separated.
* SQL authority identifiers use legacy utf8mb4_unicode_ci uniqueness AND exact stored-byte binding.
* This class never opens a connection, inspects configuration or applies DDL. */
public final class GeneralSqlContract {
    private GeneralSqlContract() {
    }
    public static final int SCHEMA_VERSION=1,MAX_LEGACY_BYTES=1048576,MAX_CANONICAL_BYTES=16384,MAX_JSON_DEPTH=128;
    public static final int MATERIAL_ONE=21065001,MATERIAL_TWO=21065002;
    public static final String AUTHORITY_SQL_TYPE="VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci";
    public static final String REQUEST_SQL_TYPE="VARBINARY(64)";
    public static final String ANCHOR="general_anchor",CANONICAL="plant_soldier_general",RECEIPT="general_receipt",FENCE="general_participant_fence",PREPARED="general_prepared",OUTBOX="general_outbox";
    public static boolean material(int id) {
        return id==MATERIAL_ONE||id==MATERIAL_TWO;
    }
    public static int cfgId(int s,int g,int l) {
        GeneralData.soldier(s);
        GeneralData.require(g>=1&&g<=5&&l>=0&&l<=100,"cfg position");
        return 8000000+s*100000+g*1000+l;
    }
    public static byte[] utf8(String value) {
        try {
            ByteBuffer b=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(value));
            byte[] out=new byte[b.remaining()];
            b.get(out);
            return out;
        }
        catch(CharacterCodingException e) {
            throw new IllegalArgumentException("malformed Unicode",e);
        }
    }
    public static String strictUtf8(byte[] value) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(value)).toString();
        }
        catch(CharacterCodingException e) {
            throw new IllegalArgumentException("malformed UTF-8",e);
        }
    }
    public static byte[] requestBytes(String value) {
        GeneralData.require(value!=null&&value.length()>=1&&value.length()<=64,"requestId length");
        for(int i=0;i<value.length();i++)GeneralData.require(value.charAt(i)>=33&&value.charAt(i)<=126,"requestId ASCII");
        return value.getBytes(StandardCharsets.US_ASCII);
    }
    public static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        }
        catch(NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
    public static int compareUtf8(String a,String b) {
        return compareBytes(utf8(a),utf8(b));
    }
    public static int compareBytes(byte[] a,byte[] b) {
        for(int i=0;i<Math.min(a.length,b.length);i++) {
            int c=Integer.compare(a[i]&255,b[i]&255);
            if(c!=0)return c;
        }
        return Integer.compare(a.length,b.length);
    }
    private interface Writer {
        void write(DataOutputStream d) throws IOException;
    }
    private static byte[] encode(String tag,Writer writer) {
        return encode(tag,SCHEMA_VERSION,writer);
    }
    private static byte[] encode(String tag,int version,Writer writer) {
        try {
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            DataOutputStream d=new DataOutputStream(b);
            text(d,tag);
            d.writeInt(version);
            writer.write(d);
            d.flush();
            return b.toByteArray();
        }
        catch(IOException impossible) {
            throw new AssertionError(impossible);
        }
    }
    private static void blob(DataOutputStream d,byte[] value)throws IOException {
        d.writeInt(value.length);
        d.write(value);
    }
    private static byte[] blob(DataInputStream d)throws IOException {
        int n=d.readInt();
        GeneralData.require(n>=0&&n<=d.available(),"binary field length");
        byte[] b=new byte[n];
        d.readFully(b);
        return b;
    }
    private static void text(DataOutputStream d,String value)throws IOException {
        blob(d,utf8(value));
    }
    private static String text(DataInputStream d)throws IOException {
        return strictUtf8(blob(d));
    }
    private static DataInputStream reader(byte[] bytes,String tag)throws IOException {
        DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes));
        GeneralData.require(tag.equals(text(d))&&d.readInt()==SCHEMA_VERSION,"binary tag/version");
        return d;
    }
    private static void end(DataInputStream d)throws IOException {
        GeneralData.require(d.available()==0,"binary trailing bytes");
    }
    private static int size(DataInputStream d)throws IOException {
        int n=d.readInt();
        GeneralData.require(n>=0&&n<=d.available(),"binary collection count");
        return n;
    }
    private static <T extends Enum<T>> T enumeration(Class<T> type,String value) {
        try {
            return Enum.valueOf(type,value);
        }
        catch(RuntimeException e) {
            throw new IllegalArgumentException("binary enumeration",e);
        }
    }
    public static byte[] sourceHash(final SourceKind kind,final byte[] source) {
        return sha256(encode("general-source",d-> {
            text(d,kind.name());
            blob(d,source);
        }));
    }
    private static void identity(DataOutputStream d,CommandIdentity c)throws IOException {
        text(d,c.action.name());
        d.writeLong(c.expectedRevision);
        d.writeInt(c.currentCfgId);
        d.writeInt(c.count);
    }
    private static CommandIdentity identity(DataInputStream d)throws IOException {
        return new CommandIdentity(enumeration(Action.class,text(d)),d.readLong(),d.readInt(),d.readInt());
    }
    private static void command(DataOutputStream d,Command c)throws IOException {
        text(d,c.player.value);
        d.writeInt(c.soldierType);
        blob(d,c.key.requestId());
        identity(d,c.identity);
    }
    private static Command command(DataInputStream d)throws IOException {
        PlayerKey p=new PlayerKey(text(d));
        int s=d.readInt();
        String id=strictUtf8(blob(d));
        return new Command(p,s,id,identity(d));
    }
    public static byte[] commandHash(final Command c) {
        return sha256(encode("general-command",d->command(d,c)));
    }
    private static void item(DataOutputStream d,ItemStack i)throws IOException {
        text(d,i.id);
        text(d,i.player.value);
        d.writeInt(i.itemId);
        d.writeInt(i.count);
        d.writeBoolean(i.isNew);
        d.writeLong(i.createTime);
        d.writeLong(i.updateTime);
        d.writeBoolean(i.invalid);
    }
    private static ItemStack item(DataInputStream d)throws IOException {
        return new ItemStack(text(d),new PlayerKey(text(d)),d.readInt(),d.readInt(),d.readBoolean(),d.readLong(),d.readLong(),d.readBoolean());
    }
    public static byte[] itemImageHash(final ItemStack i) {
        return sha256(encode("general-item-image",d->item(d,i)));
    }
    public static byte[] itemMembershipHash(Collection<ItemStack> items) {
        final List<ItemStack>a=new ArrayList<ItemStack>(GeneralData.list(items));
        a.sort((x,y)->compareUtf8(x.id,y.id));
        Set<String> ids=new HashSet<String>();
        for(ItemStack i:a)GeneralData.require(ids.add(i.id),"duplicate Item PK");
        return sha256(encode("general-item-membership",d-> {
            d.writeInt(a.size());
            for(ItemStack i:a)item(d,i);
        }));
    }
    public static byte[] catalogHash(final FrozenCatalog c) {
        return sha256(encode("general-catalog",c.sourceProofVersion,d-> {
            d.writeInt(c.rows.size());
            for(CatalogRow r:c.rows) {
                for(int n:new int[] {
                    r.id,r.soldierType,r.group,r.level,r.frontStage,r.postStage,r.frontBuild,r.frontRank,r.baseAtk,r.baseHp,r.power
                }
                )d.writeInt(n);
                d.writeInt(r.costs.size());
                for(Map.Entry<Integer,Long> e:r.costs.entrySet()) {
                    d.writeInt(e.getKey());
                    d.writeLong(e.getValue());
                }
                d.writeInt(r.effects.size());
                for(Map.Entry<Integer,Integer> e:r.effects.entrySet()) {
                    d.writeInt(e.getKey());
                    d.writeInt(e.getValue());
                }
            }
            d.writeInt(c.buildings.size());
            for(BuildingRule b:c.buildings) {
                d.writeInt(b.cfgId);
                d.writeInt(b.buildType);
                d.writeInt(b.honor);
            }
            if(c.sourceProofVersion==2) {
                d.writeInt(c.militaryChips.size());
                for(MilitaryChipRule chip:c.militaryChips) {
                    d.writeInt(chip.cfgId);
                    d.writeInt(chip.soldierType);
                    d.writeInt(chip.postStage);
                }
            }
        }));
    }
    public static byte[] encodeEnvelope(final ResultEnvelope e) {
        return encode("general-result",d-> {
            command(d,e.command);
            blob(d,e.catalogHash());
            blob(d,GeneralLegacyCodec.encodeCanonical(e.snapshot));
            d.writeInt(e.items.size());
            for(ItemStack i:e.items)item(d,i);
        });
    }
    public static ResultEnvelope decodeEnvelope(byte[] bytes) {
        try {
            DataInputStream d=reader(bytes,"general-result");
            Command c=command(d);
            byte[] h=blob(d);
            GeneralSnapshot s=GeneralLegacyCodec.decodeCanonical(blob(d));
            int n=size(d);
            List<ItemStack>a=new ArrayList<ItemStack>();
            for(int i=0;i<n;i++)a.add(item(d));
            end(d);
            ResultEnvelope e=new ResultEnvelope(c,s,a,h);
            GeneralData.require(Arrays.equals(bytes,encodeEnvelope(e)),"noncanonical envelope");
            return e;
        }
        catch(IOException e) {
            throw new IllegalArgumentException("malformed result",e);
        }
    }
    private static void token(DataOutputStream d,RowToken t)throws IOException {
        text(d,t.table.name());
        text(d,t.rowKey);
        text(d,t.incarnation);
        text(d,t.owner);
        d.writeLong(t.epoch);
        d.writeLong(t.sequence);
        d.writeLong(t.minEpoch);
        d.writeLong(t.minSequence);
        text(d,t.lifecycle.name());
        text(d,t.activePreparation);
        blob(d,t.imageHash());
    }
    private static RowToken token(DataInputStream d)throws IOException {
        return new RowToken(enumeration(TableCode.class,text(d)),text(d),text(d),text(d),d.readLong(),d.readLong(),d.readLong(),d.readLong(),enumeration(Lifecycle.class,text(d)),text(d),blob(d));
    }
    public static byte[] encodeToken(final RowToken t) {
        return encode("general-token",d->token(d,t));
    }
    public static byte[] encodePrepared(final PreparedView p) {
        byte[] encoded=encode("general-prepared",d-> {
            text(d,p.id);
            text(d,p.player.value);
            blob(d,p.commandHash());
            blob(d,p.catalogHash());
            d.writeLong(p.writeTime);
            Prerequisites r=p.prerequisites;
            d.writeInt(r.soldierType);
            d.writeBoolean(r.inDungeon);
            d.writeBoolean(r.colonelUnlocked);
            d.writeInt(r.colonelRank);
            text(d,r.buildingRowId);
            d.writeInt(r.buildingType);
            d.writeInt(r.buildingCfgId);
            d.writeInt(r.sources.size());
            for(SourceImage s:r.sources) {
                token(d,s.token);
                blob(d,s.image());
            }
            token(d,p.namespace);
            d.writeInt(p.itemTokens.size());
            for(RowToken t:p.itemTokens)token(d,t);
            blob(d,p.membershipHash());
        });
        GeneralData.require(encoded.length<=MAX_PREPARED_BYTES,"prepared budget");
        return encoded;
    }
    public static PreparedView decodePrepared(byte[] bytes) {
        GeneralData.require(bytes!=null&&bytes.length<=MAX_PREPARED_BYTES,"prepared budget");
        try {
            DataInputStream d=reader(bytes,"general-prepared");
            String id=text(d);
            PlayerKey player=new PlayerKey(text(d));
            byte[] cmd=blob(d),cat=blob(d);
            long time=d.readLong();
            int soldier=d.readInt();
            boolean dungeon=d.readBoolean(),unlock=d.readBoolean();
            int rank=d.readInt();
            String building=text(d);
            int type=d.readInt(),cfg=d.readInt(),n=size(d);
            List<SourceImage> sources=new ArrayList<SourceImage>();
            for(int i=0;i<n;i++)sources.add(new SourceImage(token(d),blob(d)));
            Prerequisites r=new Prerequisites(soldier,dungeon,unlock,rank,building,type,cfg,sources);
            RowToken ns=token(d);
            n=size(d);
            List<RowToken> tokens=new ArrayList<RowToken>();
            String previous=null;
            for(int i=0;i<n;i++) {
                RowToken t=token(d);
                GeneralData.require(previous==null||compareUtf8(previous,t.rowKey)<0,"prepared Item token ordering");
                previous=t.rowKey;
                tokens.add(t);
            }
            PreparedView p=new PreparedView(id,player,cmd,cat,r,ns,tokens,blob(d),time);
            end(d);
            GeneralData.require(Arrays.equals(bytes,encodePrepared(p)),"noncanonical prepared");
            return p;
        }
        catch(IOException e) {
            throw new IllegalArgumentException("malformed prepared",e);
        }
    }
    public static final String HOME_OWNER="GENERAL_HOME_SQL_V1";
    public static final int MAX_SOURCE_BYTES=4194304,MAX_SOURCES_BYTES=12582912,MAX_PREPARED_BYTES=16777215;

    public static final class SourceField {
        public final String name;
        public final int type;
        private final byte[] value;
        public SourceField(String name,int type,byte[] value) {
            GeneralData.require(name!=null&&name.matches("[A-Za-z_][A-Za-z0-9_]{0,127}"),"source field name");
            this.name=name;
            this.type=type;
            this.value=Objects.requireNonNull(value).clone();
            GeneralData.require(type>=0&&type<=5,"source field type");
            GeneralData.require(type!=0||value.length==0,"NULL bytes");
            if(type==1)strictUtf8(value);
            GeneralData.require(type!=2||value.length==4,"INT32 bytes");
            GeneralData.require(type!=3||value.length==8,"INT64 bytes");
            GeneralData.require(type!=4||value.length==1&&(value[0]==0||value[0]==1),"BOOL bytes");
        }
        public byte[] value() {
            return value.clone();
        }
    }

    public static final class SourceRow {
        public final TableCode table;
        public final PlayerKey player;
        public final String rowKey;
        public final List<SourceField> fields;
        public SourceRow(TableCode table,PlayerKey player,String rowKey,Collection<SourceField> fields) {
            this.table=Objects.requireNonNull(table);
            this.player=Objects.requireNonNull(player);
            this.rowKey=new PlayerKey(rowKey).value;
            TreeMap<String,SourceField> m=new TreeMap<String,SourceField>((a,b)->compareUtf8(a,b));
            for(SourceField f:GeneralData.list(fields))GeneralData.require(m.put(f.name,f)==null,"duplicate source field");
            GeneralData.require(m.size()>=1&&m.size()<=1024,"source field count");
            this.fields=GeneralData.list(m.values());
            profile(this);
        }
        public SourceField field(String name) {
            for(SourceField f:fields)if(f.name.equals(name))return f;
            return null;
        }
    }
    private static SourceField required(SourceRow r,String n,int type,boolean nullable) {
        SourceField f=r.field(n);
        GeneralData.require(f!=null&&(f.type==type||nullable&&f.type==0),"source field "+n);
        return f;
    }
    private static String str(SourceRow r,String n) {
        return strictUtf8(required(r,n,1,false).value());
    }
    private static int num(SourceRow r,String n) {
        return ByteBuffer.wrap(required(r,n,2,false).value()).getInt();
    }
    private static long lng(SourceRow r,String n) {
        return ByteBuffer.wrap(required(r,n,3,false).value()).getLong();
    }
    private static void profile(SourceRow r) {
        GeneralData.require(str(r,"playerId").equals(r.player.value),"source player identity");
        if(r.table==TableCode.SCHOOL) {
            GeneralData.require(r.rowKey.equals(r.player.value),"School key");
            for(String n:new String[] {
                "instrumentSerialized","cracksSerialized","crystalSerialized","strengthenSerialized","militarySerialized","militarySerialized3","switchInfo","generalSerialized"
            }
            )required(r,n,1,true);
        }
        else if(r.table==TableCode.ACCOUNT_CONTEXT) {
            GeneralData.require(r.rowKey.equals(r.player.value),"context key");
            str(r,"dungeonMap");
            return;
        }
        else if(r.table==TableCode.BUILDING) {
            GeneralData.require(str(r,"id").equals(r.rowKey),"building key");
            for(String n:new String[] {
                "buildingCfgId","type","status","hp","rescueCd","x","y"
            }
            )num(r,n);
            required(r,"buildIndex",1,true);
            for(String n:new String[] {
                "resUpdateTime","lastResCollectTime","lastUpgradeTime"
            }
            )GeneralData.require(lng(r,n)>=0,"building time");
            GeneralData.require(num(r,"buildingCfgId")>0&&num(r,"type")>0&&num(r,"status")!=13,"building active profile");
        }
        else throw new IllegalArgumentException("source table");
        GeneralData.require(lng(r,"createTime")>=0&&lng(r,"updateTime")>=0,"source time");
        GeneralData.require(required(r,"invalid",4,false).value()[0]==0,"inactive source");
    }
    public static byte[] encodeSourceRow(TableCode table,PlayerKey player,String key,Collection<SourceField> fields) {
        final SourceRow r=new SourceRow(table,player,key,fields);
        byte[] b=encode("general-source-row",d-> {
            text(d,r.table.name());
            text(d,r.player.value);
            text(d,r.rowKey);
            d.writeInt(r.fields.size());
            for(SourceField f:r.fields) {
                text(d,f.name);
                d.writeByte(f.type);
                blob(d,f.value());
            }
        });
        GeneralData.require(b.length<=MAX_SOURCE_BYTES,"source image budget");
        return b;
    }
    public static SourceRow decodeSourceImage(SourceImage source) {
        byte[] b=source.image();
        GeneralData.require(b.length<=MAX_SOURCE_BYTES&&Arrays.equals(sha256(b),source.token.imageHash()),"source hash/budget");
        try {
            DataInputStream d=reader(b,"general-source-row");
            TableCode table=enumeration(TableCode.class,text(d));
            PlayerKey p=new PlayerKey(text(d));
            String key=text(d);
            int n=size(d);
            GeneralData.require(n>=1&&n<=1024,"source field count");
            List<SourceField> fs=new ArrayList<SourceField>();
            String prev=null;
            for(int i=0;i<n;i++) {
                String name=text(d);
                GeneralData.require(prev==null||compareUtf8(prev,name)<0,"source field ordering");
                prev=name;
                fs.add(new SourceField(name,d.readUnsignedByte(),blob(d)));
            }
            end(d);
            SourceRow r=new SourceRow(table,p,key,fs);
            GeneralData.require(source.token.table==table&&source.token.rowKey.equals(key),"source token/header identity");
            return r;
        }
        catch(IOException e) {
            throw new IllegalArgumentException("malformed source row",e);
        }
    }
    static void home(RowToken t,String id) {
        GeneralData.require(t.owner.equals(HOME_OWNER)&&t.lifecycle==Lifecycle.ACTIVE&&t.activePreparation.equals(id)&&t.epoch>=t.minEpoch&&t.sequence>=t.minSequence,"home active token");
    }
    public static void validatePrerequisiteImages(Command command,FrozenCatalog catalog,PreparedView p) {
        GeneralData.require(p.player.equals(command.player)&&p.prerequisites.soldierType==command.soldierType&&catalog.sourceProofVersion==2,"source command/catalog version");
        GeneralData.require(Arrays.equals(p.commandHash(),commandHash(command))&&Arrays.equals(p.catalogHash(),catalog.hash()),"source command/catalog digest");
        Prerequisites q=p.prerequisites;
        GeneralData.require(q.sources.size()==3,"three source rows");
        TableCode[] order= {
            TableCode.ACCOUNT_CONTEXT,TableCode.SCHOOL,TableCode.BUILDING
        }
        ;
        SourceRow[] rows=new SourceRow[3];
        long bytes=0;
        for(int i=0;i<3;i++) {
            SourceImage si=q.sources.get(i);
            bytes+=si.image().length;
            GeneralData.require(bytes<=MAX_SOURCES_BYTES&&si.token.table==order[i],"source set/order/budget");
            home(si.token,p.id);
            rows[i]=decodeSourceImage(si);
            GeneralData.require(rows[i].player.equals(command.player),"source exact player");
        }
        home(p.namespace,p.id);
        GeneralData.require(p.namespace.table==TableCode.ITEM_NAMESPACE&&p.namespace.rowKey.equals(command.player.value),"namespace identity");
        for(RowToken t:p.itemTokens) {
            home(t,p.id);
            GeneralData.require(t.table==TableCode.ITEM,"item token table");
        }
        String map=str(rows[0],"dungeonMap");
        GeneralData.require(Arrays.asList("","Tiberium","Drill","StarWars","Cyborg","Dyzz","MoonWar","Xhjz","fgyl","xqhx").contains(map),"context map");
        GeneralData.require(q.inDungeon==!map.isEmpty(),"context correspondence");
        SourceField mf=required(rows[1],"militarySerialized3",1,false);
        GeneralData.require(mf.value().length>0,"unsupported uninitialized military source");
        List<?> a=GeneralLegacyCodec.array(GeneralLegacyCodec.parseStrictJson(mf.value(),MAX_LEGACY_BYTES));
        GeneralData.require(a.size()>=1&&a.size()<=8,"military entries");
        Set<Integer> soldiers=new HashSet<Integer>();
        boolean found=false;
        for(Object raw:a) {
            Object parsed=raw instanceof String?GeneralLegacyCodec.parseStrictJson(utf8((String)raw),MAX_LEGACY_BYTES):raw;
            Map<String,Object> obj=GeneralLegacyCodec.object(parsed);
            int s=(int)GeneralLegacyCodec.integer(obj.get("soldierType"),8,"military soldier");
            GeneralData.require(s>=1&&soldiers.add(s)&&obj.get("unlock") instanceof Boolean,"military identity/unlock");
            List<?> chips=GeneralLegacyCodec.array(obj.get("chips"));
            GeneralData.require(chips.size()<=1024,"chip count");
            int rank=0;
            for(Object chip:chips) {
                long id;
                if(chip instanceof String) {
                    String v=(String)chip;
                    GeneralData.require(v.matches("[0-9]{1,10}"),"chip spelling");
                    id=GeneralLegacyCodec.decimal(v,Integer.MAX_VALUE,"chip");
                }
                else {
                    id=GeneralLegacyCodec.integer(chip,Integer.MAX_VALUE,"chip");
                }
                GeneralData.require(id>0,"chip id");
                MilitaryChipRule cr=catalog.militaryChip((int)id);
                GeneralData.require(cr!=null&&cr.soldierType==s,"chip mapping");
                if(cr.postStage==0)rank=Math.addExact(rank,1);
                else {
                    MilitaryChipRule next=catalog.militaryChip(cr.postStage);
                    GeneralData.require(next!=null&&next.soldierType==s,"chip successor");
                }
            }
            if(s==command.soldierType) {
                found=true;
                GeneralData.require(q.colonelUnlocked==((Boolean)obj.get("unlock"))&&q.colonelRank==rank,"colonel correspondence");
            }
        }
        GeneralData.require(found,"target soldier source");
        SourceRow b=rows[2];
        int cfg=num(b,"buildingCfgId"),type=num(b,"type");
        BuildingRule actual=catalog.building(cfg);
        CatalogRow z=catalog.row(command.soldierType,1,0);
        GeneralData.require(actual!=null&&z!=null&&catalog.building(z.frontBuild)!=null&&actual.buildType==type&&q.buildingCfgId==cfg&&q.buildingType==type&&q.buildingRowId.equals(b.rowKey),"building correspondence");
    }

    public static final class MigrationPrepared {
        public final String id,operationId;
        public final PlayerKey player;
        public final SourceImage school;
        private final byte[] catalogHash;
        public MigrationPrepared(String id,PlayerKey player,String operationId,byte[] hash,SourceImage school) {
            this.id=new PlayerKey(id).value;
            this.player=Objects.requireNonNull(player);
            this.operationId=new PlayerKey(operationId).value;
            GeneralData.require(hash.length==32,"migration catalog hash");
            catalogHash=hash.clone();
            this.school=Objects.requireNonNull(school);
            SourceRow r=decodeSourceImage(school);
            GeneralData.require(r.table==TableCode.SCHOOL&&r.player.equals(player),"migration School");
            home(school.token,id);
        }
        public byte[] catalogHash() {
            return catalogHash.clone();
        }
    }
    public static byte[] encodeMigrationPrepared(final MigrationPrepared p) {
        byte[] b=encode("general-migration-prepared",d-> {
            text(d,p.id);
            text(d,p.player.value);
            text(d,p.operationId);
            blob(d,p.catalogHash());
            blob(d,encodeToken(p.school.token));
            blob(d,p.school.image());
        });
        GeneralData.require(b.length<=MAX_PREPARED_BYTES,"prepared budget");
        return b;
    }
    public static MigrationPrepared decodeMigrationPrepared(byte[] b) {
        GeneralData.require(b!=null&&b.length<=MAX_PREPARED_BYTES,"prepared budget");
        try {
            DataInputStream d=reader(b,"general-migration-prepared");
            String id=text(d);
            PlayerKey p=new PlayerKey(text(d));
            String op=text(d);
            byte[] h=blob(d);
            DataInputStream td=reader(blob(d),"general-token");
            RowToken t=token(td);
            end(td);
            MigrationPrepared m=new MigrationPrepared(id,p,op,h,new SourceImage(t,blob(d)));
            end(d);
            GeneralData.require(Arrays.equals(b,encodeMigrationPrepared(m)),"noncanonical migration preparation");
            return m;
        }
        catch(IOException e) {
            throw new IllegalArgumentException("malformed migration preparation",e);
        }
    }
    public static byte[] migrationCommandHash(final MigrationInput i) {
        return sha256(encode("general-migration-command",d-> {
            text(d,i.player.value);
            text(d,i.operationId);
            text(d,i.sourceKind.name());
            blob(d,i.sourceHash());
            blob(d,encodeToken(i.sourceToken));
            text(d,i.prepared.id);
        }));
    }
    public static void validateMigrationSource(MigrationInput i,MigrationPrepared p) {
        GeneralData.require(i.player.equals(p.player)&&i.operationId.equals(p.operationId)&&i.prepared.id.equals(p.id)&&Arrays.equals(encodeToken(i.sourceToken),encodeToken(p.school.token)),"migration identity/token");
        SourceField f=decodeSourceImage(p.school).field("generalSerialized");
        byte[] raw=f.value();
        SourceKind kind=f.type==0?SourceKind.NULL:SourceKind.EMPTY;
        for(byte v:raw)if(v!=32&&v!=9&&v!=10&&v!=13) {
            kind=SourceKind.JSON;
            break;
        }
        GeneralData.require(kind==i.sourceKind&&Arrays.equals(raw,i.source())&&Arrays.equals(sourceHash(kind,raw),i.sourceHash()),"migration source correspondence");
    }
    /** Read-only structural admission on the explicitly injected schema, before business writes. */
    public static void validateSchema(java.sql.Connection c) throws java.sql.SQLException {
        java.sql.DatabaseMetaData md=c.getMetaData();
        GeneralData.require(md.getDriverName().equals("MySQL Connector Java")&&md.getDriverVersion().contains("5.1.29"),"unsupported JDBC driver");
        GeneralData.require(md.getDatabaseProductName().equals("MySQL")&&md.getDatabaseMajorVersion()==5&&md.getDatabaseMinorVersion()==7,"unsupported server version");
        String schema=c.getCatalog();
        GeneralData.require(schema!=null&&!schema.isEmpty(),"explicit schema required");
        try(java.sql.PreparedStatement st=c.prepareStatement("SELECT DEFAULT_CHARACTER_SET_NAME,DEFAULT_COLLATION_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME=?")) {
            st.setString(1,schema);
            try(java.sql.ResultSet rs=st.executeQuery()) {
                GeneralData.require(rs.next()&&"utf8mb4".equals(rs.getString(1))&&"utf8mb4_unicode_ci".equals(rs.getString(2)),"schema charset/collation");
            }
        }
        String[] specs= {
            "general_anchor|playerId|playerId:varchar(64):NO:utf8mb4_unicode_ci,schemaVersion:int(11):NO:-,state:varchar(16):NO:ascii_bin,sequence:bigint(20):NO:-,catalogHash:binary(32):NO:-,sourceKind:varchar(8):NO:ascii_bin,sourceHash:binary(32):NO:-,rawSource:mediumblob:NO:-,migrationOperation:varchar(64):NO:utf8mb4_unicode_ci,migrationPreparation:varchar(64):NO:utf8mb4_unicode_ci,importedCount:int(11):NO:-","plant_soldier_general|playerId|playerId:varchar(64):NO:utf8mb4_unicode_ci,schemaVersion:int(11):NO:-,sequence:bigint(20):NO:-,payload:mediumblob:NO:-,payloadHash:binary(32):NO:-","general_receipt|playerId,soldierType,requestId|playerId:varchar(64):NO:utf8mb4_unicode_ci,soldierType:int(11):NO:-,requestId:varbinary(64):NO:-,fingerprint:varbinary(96):NO:-,action:varchar(8):NO:ascii_bin,expectedRevision:bigint(20):NO:-,currentCfgId:int(11):NO:-,count:int(11):NO:-,resultRevision:bigint(20):NO:-,origin:varchar(20):NO:ascii_bin,result:mediumblob:YES:-,resultHash:binary(32):YES:-","general_participant_fence|playerId,tableCode,rowKey,incarnation|playerId:varchar(64):NO:utf8mb4_unicode_ci,tableCode:varchar(20):NO:ascii_bin,rowKey:varchar(64):NO:utf8mb4_unicode_ci,incarnation:varchar(64):NO:utf8mb4_unicode_ci,owner:varchar(64):NO:utf8mb4_unicode_ci,epoch:bigint(20):NO:-,committedSeq:bigint(20):NO:-,minEpoch:bigint(20):NO:-,minSequence:bigint(20):NO:-,lifecycle:varchar(16):NO:ascii_bin,activePreparation:varchar(64):NO:utf8mb4_unicode_ci,imageHash:binary(32):NO:-","general_prepared|id|id:varchar(64):NO:utf8mb4_unicode_ci,playerId:varchar(64):NO:utf8mb4_unicode_ci,operationKind:varchar(8):NO:ascii_bin,operationId:varchar(64):NO:utf8mb4_unicode_ci,commandHash:binary(32):NO:-,catalogHash:binary(32):NO:-,payload:mediumblob:NO:-,payloadHash:binary(32):NO:-,status:varchar(16):NO:ascii_bin,terminalSoldier:int(11):YES:-,terminalRequest:varbinary(64):YES:-,terminalMigration:varchar(64):YES:utf8mb4_unicode_ci","general_outbox|playerId,sequence,eventKind|playerId:varchar(64):NO:utf8mb4_unicode_ci,sequence:bigint(20):NO:-,eventKind:varchar(20):NO:ascii_bin,soldierType:int(11):NO:-,requestId:varbinary(64):NO:-,payload:mediumblob:NO:-,payloadHash:binary(32):NO:-,delivered:int(11):NO:-","item|id|id:varchar(64):NO:utf8mb4_unicode_ci,playerId:varchar(64):YES:utf8mb4_unicode_ci,itemId:int(11):NO:-,itemCount:int(11):NO:-,isNew:int(11):NO:-,createTime:bigint(20):NO:-,updateTime:bigint(20):NO:-,invalid:int(11):NO:-"
        }
        ;
        for(String spec:specs) {
            String[] parts=spec.split("\\|");
            String table=parts[0];
            try(java.sql.PreparedStatement st=c.prepareStatement("SELECT ENGINE,TABLE_COLLATION FROM information_schema.TABLES WHERE TABLE_SCHEMA=? AND TABLE_NAME=?")) {
                st.setString(1,schema);
                st.setString(2,table);
                try(java.sql.ResultSet rs=st.executeQuery()) {
                    GeneralData.require(rs.next()&&"InnoDB".equals(rs.getString(1))&&"utf8mb4_unicode_ci".equals(rs.getString(2)),"table engine/collation "+table);
                }
            }
            Map<String,String> actual=new LinkedHashMap<String,String>();
            try(java.sql.PreparedStatement st=c.prepareStatement("SELECT COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COLLATION_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? ORDER BY ORDINAL_POSITION")) {
                st.setString(1,schema);
                st.setString(2,table);
                try(java.sql.ResultSet rs=st.executeQuery()) {
                    while(rs.next()) {
                        String coll=rs.getString(4);
                        actual.put(rs.getString(1),rs.getString(2)+":"+rs.getString(3)+":"+(coll==null?"-":coll));
                    }
                }
            }
            Map<String,String> expected=new LinkedHashMap<String,String>();
            for(String col:parts[2].split(",")) {
                int i=col.indexOf(':');
                expected.put(col.substring(0,i),col.substring(i+1));
            }
            GeneralData.require(actual.equals(expected),"unsupported columns "+table);
            StringBuilder key=new StringBuilder();
            try(java.sql.PreparedStatement st=c.prepareStatement("SELECT COLUMN_NAME,SUB_PART FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? AND INDEX_NAME='PRIMARY' ORDER BY SEQ_IN_INDEX")) {
                st.setString(1,schema);
                st.setString(2,table);
                try(java.sql.ResultSet rs=st.executeQuery()) {
                    while(rs.next()) {
                        GeneralData.require(rs.getObject(2)==null,"prefix primary key");
                        if(key.length()>0)key.append(',');
                        key.append(rs.getString(1));
                    }
                }
            }
            GeneralData.require(key.toString().equals(parts[1]),"unsupported primary key "+table);
            Map<String,String> indexes=new TreeMap<String,String>();
            try(java.sql.PreparedStatement st=c.prepareStatement("SELECT INDEX_NAME,NON_UNIQUE,COLUMN_NAME,SUB_PART FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? ORDER BY INDEX_NAME,SEQ_IN_INDEX")) {
                st.setString(1,schema);
                st.setString(2,table);
                try(java.sql.ResultSet rs=st.executeQuery()) {
                    while(rs.next()) {
                        GeneralData.require(rs.getObject(4)==null,"prefix index");
                        String name=rs.getString(1);
                        String value=indexes.get(name);
                        indexes.put(name,(value==null?rs.getInt(2)+":":value+",")+rs.getString(3));
                    }
                }
            }
            Map<String,String> wanted=new TreeMap<String,String>();
            wanted.put("PRIMARY","0:"+parts[1]);
            if(table.equals("item")||table.equals(PREPARED))wanted.put("playerId_index","1:playerId");
            GeneralData.require(indexes.equals(wanted),"unsupported indexes "+table);
            List<String> fks=new ArrayList<String>();
            try(java.sql.PreparedStatement st=c.prepareStatement("SELECT COLUMN_NAME,REFERENCED_TABLE_SCHEMA,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=? AND TABLE_NAME=? AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY CONSTRAINT_NAME,ORDINAL_POSITION")) {
                st.setString(1,schema);
                st.setString(2,table);
                try(java.sql.ResultSet rs=st.executeQuery()) {
                    while(rs.next())fks.add(rs.getString(1)+":"+rs.getString(2)+":"+rs.getString(3)+":"+rs.getString(4));
                }
            }
            boolean child=table.equals(CANONICAL)||table.equals(RECEIPT)||table.equals(OUTBOX);
            GeneralData.require(fks.equals(child?Collections.singletonList("playerId:"+schema+":"+ANCHOR+":playerId"):Collections.<String>emptyList()),"unsupported foreign keys "+table);
        }
    }
}
