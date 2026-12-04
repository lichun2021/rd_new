package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.sql.*;
import java.util.*;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralData.*;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralSqlContract.MigrationPrepared;
/** Disconnected single-primary transaction owner. No datasource, bootstrap or external effects. */
public final class GeneralJdbcStore {
    private final ConnectionFactory connections;
    private final FrozenCatalog catalog;
    public GeneralJdbcStore(ConnectionFactory connections,FrozenCatalog catalog) {
        this.connections=Objects.requireNonNull(connections);
        this.catalog=Objects.requireNonNull(catalog);
    }
    private interface Work<T> {
        T run(Connection c)throws SQLException;
    }
    private interface Failure<T> {
        T outcome(boolean unknown,String detail);
    }
    private <T>T transaction(Work<T> work,Failure<T> failure) {
        Connection c=null;
        boolean begun=false,committing=false;
        try {
            c=connections.open();
            GeneralData.require(c!=null&&!c.isClosed()&&c.getAutoCommit(),"fresh autocommit Connection required");
            GeneralSqlContract.validateSchema(c);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            GeneralData.require(c.getTransactionIsolation()==Connection.TRANSACTION_READ_COMMITTED,"READ COMMITTED required");
            c.setAutoCommit(false);
            begun=true;
            T result=work.run(c);
            committing=true;
            c.commit();
            return result;
        }
        catch(SQLException|RuntimeException e) {
            boolean unknown=committing;
            if(begun&&!committing)try {
                c.rollback();
            }
            catch(SQLException rollback) {
                unknown=true;
            }
            return failure.outcome(unknown,e.getClass().getSimpleName()+": "+e.getMessage());
        }
        finally {
            if(c!=null)try {
                c.close();
            }
            catch(SQLException ignored) {
                /* commit acknowledgement already determines result */
            }
        }
    }
    private static PreparedStatement statement(Connection c,String sql,Object... args)throws SQLException {
        PreparedStatement s=c.prepareStatement(sql);
        try {
            for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);
            return s;
        }
        catch(SQLException e) {
            s.close();
            throw e;
        }
    }
    private static void update(Connection c,String sql,Object... args)throws SQLException {
        try(PreparedStatement s=statement(c,sql,args)) {
            GeneralData.require(s.executeUpdate()==1,"SQL affected rows");
        }
    }
    private static void exact(String actual,String expected,String field) {
        GeneralData.require(actual!=null&&actual.equals(expected),"exact SQL identity "+field);
    }
    private static void bytes(byte[] actual,byte[] expected,String field) {
        GeneralData.require(Arrays.equals(actual,expected),"digest/bytes "+field);
    }
    private static final class Anchor {
        String state,operation,preparation;
        long sequence;
        int imports;
        boolean created;
        SourceKind kind;
        byte[] raw,sourceHash;
    }
    private Anchor anchor(Connection c,PlayerKey p,boolean create)throws SQLException {
        boolean created=false;
        if(create)try(PreparedStatement s=statement(c,"INSERT INTO general_anchor (playerId,schemaVersion,state,sequence,catalogHash,sourceKind,sourceHash,rawSource,migrationOperation,migrationPreparation,importedCount) VALUES (?,1,'INIT',0,?,'NULL',?,?,'INIT','INIT',0)",p.value,new byte[32],new byte[32],new byte[0])) {
            s.executeUpdate();
            created=true;
        }
        catch(SQLException e) {
            if(e.getErrorCode()!=1062)throw e;
        }
        try(PreparedStatement s=statement(c,"SELECT * FROM general_anchor WHERE playerId=? FOR UPDATE",p.value);
        ResultSet r=s.executeQuery()) {
            if(!r.next())return null;
            exact(r.getString("playerId"),p.value,"anchor player");
            GeneralData.require(r.getInt("schemaVersion")==1,"anchor schema version");
            Anchor a=new Anchor();
            a.created=created;
            a.state=r.getString("state");
            a.sequence=r.getLong("sequence");
            a.operation=r.getString("migrationOperation");
            a.preparation=r.getString("migrationPreparation");
            a.imports=r.getInt("importedCount");
            GeneralData.require(a.sequence>=0&&a.imports>=0&&a.imports<=512,"anchor counters");
            if(a.state.equals("CANONICAL")) {
                byte[] raw=r.getBytes("rawSource");
                GeneralData.require(raw.length<=GeneralSqlContract.MAX_LEGACY_BYTES,"anchor raw budget");
                SourceKind kind=SourceKind.valueOf(r.getString("sourceKind"));
                bytes(r.getBytes("sourceHash"),GeneralSqlContract.sourceHash(kind,raw),"anchor source");
                a.kind=kind;
                a.raw=raw;
                a.sourceHash=r.getBytes("sourceHash");
            }
            return a;
        }
    }
    private GeneralSnapshot canonical(Connection c,PlayerKey p,Anchor a)throws SQLException {
        GeneralData.require(a!=null&&a.state.equals("CANONICAL"),"canonical marker");
        GeneralSnapshot snapshot;
        try(PreparedStatement s=statement(c,"SELECT * FROM plant_soldier_general WHERE playerId=? FOR UPDATE",p.value);
        ResultSet r=s.executeQuery()) {
            GeneralData.require(r.next(),"canonical missing");
            exact(r.getString("playerId"),p.value,"canonical player");
            byte[] payload=r.getBytes("payload");
            GeneralData.require(r.getInt("schemaVersion")==1&&r.getLong("sequence")==a.sequence,"canonical schema/sequence");
            bytes(r.getBytes("payloadHash"),GeneralSqlContract.sha256(payload),"canonical hash");
            snapshot=GeneralLegacyCodec.decodeCanonical(payload);
            GeneralData.require(snapshot.sequence==a.sequence,"canonical payload sequence");
            bytes(payload,GeneralLegacyCodec.encodeCanonical(snapshot),"canonical encoding");
        }
        try(PreparedStatement s=statement(c,"SELECT * FROM general_prepared WHERE id=? FOR UPDATE",a.preparation);
        ResultSet r=s.executeQuery()) {
            GeneralData.require(r.next(),"migration preparation missing");
            exact(r.getString("id"),a.preparation,"migration prepare id");
            exact(r.getString("playerId"),p.value,"migration prepare player");
            GeneralData.require("MIGRATE".equals(r.getString("operationKind"))&&"CONSUMED".equals(r.getString("status")),"migration preparation status");
            exact(r.getString("terminalMigration"),a.operation,"migration terminal");
            exact(r.getString("operationId"),a.operation,"migration operation");
            byte[] payload=r.getBytes("payload");
            bytes(r.getBytes("payloadHash"),GeneralSqlContract.sha256(payload),"migration payload");
            MigrationPrepared mp=GeneralSqlContract.decodeMigrationPrepared(payload);
            exact(mp.id,a.preparation,"migration payload id");
            exact(mp.operationId,a.operation,"migration payload operation");
            GeneralData.require(mp.player.equals(p),"migration payload player");
            bytes(r.getBytes("catalogHash"),mp.catalogHash(),"migration payload catalog");
            MigrationInput original=new MigrationInput(p,a.operation,a.kind,a.raw,a.sourceHash,mp.school.token,new PreparedHandle(mp.id,GeneralSqlContract.sha256(payload)));
            GeneralSqlContract.validateMigrationSource(original,mp);
            bytes(r.getBytes("commandHash"),GeneralSqlContract.migrationCommandHash(original),"migration durable command");
        }
        // The migration source is retained and domain-hash checked by anchor().
        // Count equality alone cannot detect a valid-looking receipt substitution.
        MigrationBundle source=GeneralLegacyCodec.decodeLegacy(a.kind==SourceKind.NULL?null:a.raw);
        Map<RequestKey,ImportedReceipt> expectedImports=new HashMap<RequestKey,ImportedReceipt>();
        for(ImportedReceipt receipt:source.receipts) {
            RequestKey key=new RequestKey(p,receipt.soldierType,GeneralSqlContract.strictUtf8(receipt.requestId()));
            GeneralData.require(expectedImports.put(key,receipt)==null,"duplicate source receipt");
        }
        GeneralData.require(expectedImports.size()==a.imports,"source imported count");
        int imports=0;
        long core=0;
        try(PreparedStatement s=statement(c,"SELECT * FROM general_receipt WHERE playerId=? ORDER BY soldierType,requestId FOR UPDATE",p.value);
        ResultSet r=s.executeQuery()) {
            while(r.next()) {
                exact(r.getString("playerId"),p.value,"receipt player");
                int soldier=r.getInt("soldierType");
                new RequestKey(p,soldier,GeneralSqlContract.strictUtf8(r.getBytes("requestId")));
                CommandIdentity id=receiptIdentity(r);
                GeneralData.require(r.getLong("resultRevision")==Math.addExact(id.expectedRevision,1)&&r.getLong("resultRevision")<=snapshot.soldier(soldier).revision,"receipt revision consistency");
                String origin=r.getString("origin");
                if(origin.equals("LEGACY_IMPORTED")) {
                    imports++;
                    GeneralData.require(r.getBytes("result")==null&&r.getBytes("resultHash")==null,"legacy result invented");
                    GeneralData.require(GeneralLegacyCodec.receiptIdentity(soldier,GeneralSqlContract.strictUtf8(r.getBytes("fingerprint"))).equals(id),"legacy receipt identity");
                    ImportedReceipt original=expectedImports.remove(new RequestKey(p,soldier,GeneralSqlContract.strictUtf8(r.getBytes("requestId"))));
                    GeneralData.require(original!=null,"imported receipt absent from source");
                    bytes(r.getBytes("fingerprint"),original.fingerprint(),"imported source fingerprint");
                    GeneralData.require(original.identity.equals(id)&&original.resultRevision==r.getLong("resultRevision"),"imported source identity/revision");
                }
                else {
                    GeneralData.require(origin.equals("CORE_COMMITTED"),"receipt origin");
                    core=Math.addExact(core,1);
                    ResultEnvelope e=decodeResult(r,p,soldier,id);
                    GeneralData.require(e.snapshot.sequence<=snapshot.sequence,"result sequence in future");
                    try(PreparedStatement out=statement(c,"SELECT * FROM general_outbox WHERE playerId=? AND sequence=? AND eventKind='GENERAL_COMMITTED' FOR UPDATE",p.value,e.snapshot.sequence);
                    ResultSet ob=out.executeQuery()) {
                        GeneralData.require(ob.next(),"outbox missing");
                        exact(ob.getString("playerId"),p.value,"outbox player");
                        GeneralData.require(ob.getInt("soldierType")==soldier&&ob.getInt("delivered")==0,"outbox metadata");
                        bytes(ob.getBytes("requestId"),e.command.key.requestId(),"outbox request");
                        bytes(ob.getBytes("payload"),r.getBytes("result"),"outbox immutable result");
                        bytes(ob.getBytes("payloadHash"),r.getBytes("resultHash"),"outbox hash");
                    }
                }
            }
        }
        GeneralData.require(expectedImports.isEmpty()&&imports==a.imports&&core==a.sequence,"receipt source set/counts/sequence");
        try(PreparedStatement out=statement(c,"SELECT COUNT(*) FROM general_outbox WHERE playerId=?",p.value);
        ResultSet r=out.executeQuery()) {
            r.next();
            GeneralData.require(r.getLong(1)==core,"outbox count");
        }
        return snapshot;
    }
    private static CommandIdentity receiptIdentity(ResultSet r)throws SQLException {
        return new CommandIdentity(Action.valueOf(r.getString("action")),r.getLong("expectedRevision"),r.getInt("currentCfgId"),r.getInt("count"));
    }
    private ResultEnvelope decodeResult(ResultSet r,PlayerKey p,int soldier,CommandIdentity identity)throws SQLException {
        byte[] encoded=r.getBytes("result");
        GeneralData.require(encoded!=null,"new receipt result missing");
        bytes(r.getBytes("resultHash"),GeneralSqlContract.sha256(encoded),"receipt result");
        ResultEnvelope e=GeneralSqlContract.decodeEnvelope(encoded);
        GeneralData.require(e.command.player.equals(p)&&e.command.soldierType==soldier&&e.command.identity.equals(identity)&&e.snapshot.soldier(soldier).revision==Math.addExact(identity.expectedRevision,1)&&e.snapshot.sequence>0,"result command identity/revision");
        bytes(e.command.key.requestId(),r.getBytes("requestId"),"result request");
        bytes(r.getBytes("fingerprint"),GeneralSqlContract.utf8(identity.fingerprint()),"new fingerprint");
        return e;
    }
    private static final class Receipt {
        boolean legacy;
        ResultEnvelope result;
    }
    private Receipt receipt(Connection c,RequestKey key,CommandIdentity identity)throws SQLException {
        try(PreparedStatement s=statement(c,"SELECT * FROM general_receipt WHERE playerId=? AND soldierType=? AND requestId=? FOR UPDATE",key.player.value,key.soldierType,key.requestId());
        ResultSet r=s.executeQuery()) {
            if(!r.next())return null;
            exact(r.getString("playerId"),key.player.value,"receipt player");
            bytes(r.getBytes("requestId"),key.requestId(),"request key");
            GeneralData.require(identity.equals(receiptIdentity(r)),"request payload conflict");
            // Old raw fingerprint equality is intentionally stricter than normalized identity.
            bytes(r.getBytes("fingerprint"),GeneralSqlContract.utf8(identity.fingerprint()),"request fingerprint conflict");
            Receipt result=new Receipt();
            result.legacy="LEGACY_IMPORTED".equals(r.getString("origin"));
            if(!result.legacy)result.result=decodeResult(r,key.player,key.soldierType,identity);
            return result;
        }
    }
    private byte[] preparation(Connection c,PlayerKey p,PreparedHandle h,String kind,byte[] commandHash,String operationId)throws SQLException {
        GeneralData.require(h!=null,"missing preparation");
        try(PreparedStatement s=statement(c,"SELECT * FROM general_prepared WHERE id=? FOR UPDATE",h.id);
        ResultSet r=s.executeQuery()) {
            GeneralData.require(r.next(),"preparation missing");
            exact(r.getString("id"),h.id,"prepare id");
            exact(r.getString("playerId"),p.value,"prepare player");
            exact(r.getString("operationId"),operationId,"prepare operation");
            GeneralData.require(kind.equals(r.getString("operationKind"))&&"HOME_PREPARED".equals(r.getString("status")),"prepare kind/status");
            GeneralData.require(r.getObject("terminalSoldier")==null&&r.getBytes("terminalRequest")==null&&r.getString("terminalMigration")==null,"nonterminal preparation");
            bytes(r.getBytes("commandHash"),commandHash,"prepare command");
            bytes(r.getBytes("catalogHash"),catalog.hash(),"prepare catalog");
            byte[] payload=r.getBytes("payload");
            GeneralData.require(payload.length<=GeneralSqlContract.MAX_PREPARED_BYTES,"prepared payload budget");
            bytes(r.getBytes("payloadHash"),h.payloadHash(),"prepared handle");
            bytes(h.payloadHash(),GeneralSqlContract.sha256(payload),"prepared payload");
            return payload;
        }
    }
    private void fences(Connection c,PlayerKey p,String id,Collection<RowToken> expected)throws SQLException {
        List<RowToken> tokens=new ArrayList<RowToken>(expected);
        tokens.sort((a,b)-> {
            int v=a.table.name().compareTo(b.table.name());
            if(v==0)v=GeneralSqlContract.compareUtf8(a.rowKey,b.rowKey);
            if(v==0)v=GeneralSqlContract.compareUtf8(a.incarnation,b.incarnation);
            return v;
        });
        Set<String> seen=new HashSet<String>();
        for(RowToken t:tokens) {
            GeneralSqlContract.home(t,id);
            GeneralData.require(seen.add(t.table.name()+"\u0000"+t.rowKey),"duplicate token identity");
            try(PreparedStatement s=statement(c,"SELECT * FROM general_participant_fence WHERE playerId=? AND tableCode=? AND rowKey=? ORDER BY BINARY incarnation FOR UPDATE",p.value,t.table.name(),t.rowKey);
            ResultSet r=s.executeQuery()) {
                boolean found=false;
                while(r.next()) {
                    exact(r.getString("playerId"),p.value,"fence player");
                    exact(r.getString("rowKey"),t.rowKey,"fence row key");
                    RowToken actual=new RowToken(TableCode.valueOf(r.getString("tableCode")),r.getString("rowKey"),r.getString("incarnation"),r.getString("owner"),r.getLong("epoch"),r.getLong("committedSeq"),r.getLong("minEpoch"),r.getLong("minSequence"),Lifecycle.valueOf(r.getString("lifecycle")),r.getString("activePreparation"),r.getBytes("imageHash"));
                    if(actual.incarnation.equals(t.incarnation)) {
                        GeneralData.require(!found,"duplicate current incarnation");
                        found=true;
                        bytes(GeneralSqlContract.encodeToken(actual),GeneralSqlContract.encodeToken(t),"complete original fence token");
                    }
                    else GeneralData.require(actual.lifecycle==Lifecycle.TOMBSTONE,"another active incarnation");
                }
                GeneralData.require(found,"fence missing");
            }
        }
    }
    public MigrationOutcome migrate(final MigrationInput input) {
        Objects.requireNonNull(input);
        return transaction(c-> {
            Anchor a=anchor(c,input.player,true);
            if(a.state.equals("CANONICAL")) {
                try {
                    return new MigrationOutcome(MigrationStatus.ALREADY_MIGRATED,a.operation,canonical(c,input.player,a),"durable winner");
                }
                catch(IllegalArgumentException e) {
                    return new MigrationOutcome(MigrationStatus.CANONICAL_CORRUPT,a.operation,null,e.getMessage());
                }
            }
            GeneralData.require(a.state.equals("INIT"),"unsupported anchor state");
            // An INIT row may only be the uncommitted row created by this invocation.
            GeneralData.require(a.created&&a.operation.equals("INIT")&&a.preparation.equals("INIT")&&a.sequence==0,"invalid INIT marker");
            byte[] payload=preparation(c,input.player,input.prepared,"MIGRATE",GeneralSqlContract.migrationCommandHash(input),input.operationId);
            MigrationPrepared p=GeneralSqlContract.decodeMigrationPrepared(payload);
            GeneralSqlContract.validateMigrationSource(input,p);
            bytes(p.catalogHash(),catalog.hash(),"migration catalog");
            fences(c,input.player,p.id,Collections.singletonList(p.school.token));
            MigrationBundle b=GeneralLegacyCodec.decodeLegacy(input.sourceKind==SourceKind.NULL?null:input.source());
            bytes(b.sourceHash(),input.sourceHash(),"migration decoded source");
            GeneralData.require(b.sourceKind==input.sourceKind,"migration decoded kind");
            byte[] canonical=GeneralLegacyCodec.encodeCanonical(b.snapshot);
            update(c,"INSERT INTO plant_soldier_general (playerId,schemaVersion,sequence,payload,payloadHash) VALUES (?,1,?,?,?)",input.player.value,b.snapshot.sequence,canonical,GeneralSqlContract.sha256(canonical));
            for(ImportedReceipt r:b.receipts)insertReceipt(c,input.player,r.soldierType,r.requestId(),r.fingerprint(),r.identity,r.resultRevision,"LEGACY_IMPORTED",null);
            update(c,"UPDATE general_anchor SET state='CANONICAL',sequence=?,catalogHash=?,sourceKind=?,sourceHash=?,rawSource=?,migrationOperation=?,migrationPreparation=?,importedCount=? WHERE playerId=? AND state='INIT'",b.snapshot.sequence,catalog.hash(),b.sourceKind.name(),b.sourceHash(),b.rawSource(),input.operationId,p.id,b.receipts.size(),input.player.value);
            update(c,"UPDATE general_prepared SET status='CONSUMED',terminalMigration=? WHERE id=? AND status='HOME_PREPARED'",input.operationId,p.id);
            return new MigrationOutcome(MigrationStatus.MIGRATED,input.operationId,b.snapshot,"committed after acknowledgement");
        }
        ,(u,d)->new MigrationOutcome(u?MigrationStatus.UNKNOWN:MigrationStatus.REJECTED,input.operationId,null,d));
    }
    public LoadOutcome loadCanonical(final PlayerKey player) {
        Objects.requireNonNull(player);
        return transaction(c-> {
            Anchor a=anchor(c,player,false);
            if(a==null)return new LoadOutcome(LoadStatus.NOT_MIGRATED,null,"absent marker");
            try {
                return new LoadOutcome(LoadStatus.LOADED,canonical(c,player,a),"canonical");
            }
            catch(IllegalArgumentException e) {
                return new LoadOutcome(LoadStatus.CANONICAL_CORRUPT,null,e.getMessage());
            }
        }
        ,(u,d)->new LoadOutcome(LoadStatus.UNKNOWN,null,d));
    }
    private void insertReceipt(Connection c,PlayerKey player,int soldier,byte[] request,byte[] fingerprint,CommandIdentity identity,long revision,String origin,byte[] result)throws SQLException {
        update(c,"INSERT INTO general_receipt (playerId,soldierType,requestId,fingerprint,action,expectedRevision,currentCfgId,count,resultRevision,origin,result,resultHash) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",player.value,soldier,request,fingerprint,identity.action.name(),identity.expectedRevision,identity.currentCfgId,identity.count,revision,origin,result,result==null?null:GeneralSqlContract.sha256(result));
    }
    private void advance(Connection c,PlayerKey p,RowToken t,byte[] image)throws SQLException {
        long sequence=Math.addExact(t.sequence,1);
        update(c,"UPDATE general_participant_fence SET committedSeq=?,imageHash=? WHERE playerId=? AND tableCode=? AND rowKey=? AND incarnation=? AND committedSeq=? AND epoch=?",sequence,image,p.value,t.table.name(),t.rowKey,t.incarnation,t.sequence,t.epoch);
    }
    private static final class LockedPrepared {
        final PreparedView view;
        final List<ItemStack> items;
        final Map<String,RowToken> byId;
        LockedPrepared(PreparedView view,List<ItemStack> items,Map<String,RowToken> byId) {
            this.view=view;this.items=items;this.byId=byId;
        }
    }
    /** Shared read-only proof check for execute and definitive absence recovery. */
    private LockedPrepared lockPrepared(Connection c,Command command,PreparedHandle handle)throws SQLException {
        byte[] payload=preparation(c,command.player,handle,"EXECUTE",GeneralSqlContract.commandHash(command),command.key.requestText());
        PreparedView p=GeneralSqlContract.decodePrepared(payload);
        exact(p.id,handle.id,"prepared payload id");
        GeneralSqlContract.validatePrerequisiteImages(command,catalog,p);
        List<RowToken> tokens=new ArrayList<RowToken>();
        for(SourceImage si:p.prerequisites.sources)tokens.add(si.token);
        tokens.add(p.namespace);tokens.addAll(p.itemTokens);
        fences(c,command.player,p.id,tokens);
        List<ItemStack> items=JdbcItemRows.lock(c,command.player);
        bytes(p.membershipHash(),GeneralSqlContract.itemMembershipHash(items),"complete Item membership");
        bytes(p.namespace.imageHash(),p.membershipHash(),"namespace membership");
        GeneralData.require(items.size()==p.itemTokens.size(),"complete Item token count");
        Map<String,RowToken> byId=new HashMap<String,RowToken>();
        for(RowToken t:p.itemTokens)GeneralData.require(byId.put(t.rowKey,t)==null,"duplicate item token");
        for(ItemStack item:items) {
            RowToken token=byId.get(item.id);
            GeneralData.require(token!=null,"Item token missing");
            bytes(token.imageHash(),GeneralSqlContract.itemImageHash(item),"locked Item image");
        }
        return new LockedPrepared(p,items,byId);
    }
    private void proveAbsentAttempt(Connection c,RequestKey key,CommandIdentity identity)throws SQLException {
        Command command=new Command(key.player,key.soldierType,key.requestText(),identity);
        PreparedHandle handle=null;
        // Use a stored original image, never synthesize authority from current rows.
        // More than one live proof is ambiguous and is conservatively UNKNOWN.
        try(PreparedStatement s=statement(c,"SELECT id,payloadHash FROM general_prepared WHERE playerId=? AND operationKind='EXECUTE' AND commandHash=? AND status='HOME_PREPARED' ORDER BY BINARY id FOR UPDATE",key.player.value,GeneralSqlContract.commandHash(command));
        ResultSet r=s.executeQuery()) {
            while(r.next()) {
                GeneralData.require(handle==null,"ambiguous absence preparation");
                handle=new PreparedHandle(r.getString("id"),r.getBytes("payloadHash"));
            }
        }
        GeneralData.require(handle!=null,"absence lacks durable preparation");
        lockPrepared(c,command,handle);
    }
    public CommitOutcome execute(final Command command,final PreparedHandle handle) {
        Objects.requireNonNull(command);
        return transaction(c-> {
            Anchor a=anchor(c,command.player,false);
            GeneralData.require(a!=null,"not migrated");
            GeneralSnapshot current=canonical(c,command.player,a);
            Receipt old=receipt(c,command.key,command.identity);
            if(old!=null)return new CommitOutcome(old.legacy?CommitStatus.LEGACY_DUPLICATE:CommitStatus.REPLAY,old.result,old.legacy?current:null,"durable receipt");
            LockedPrepared locked=lockPrepared(c,command,handle);
            PreparedView p=locked.view;
            List<ItemStack> items=locked.items;
            Map<String,RowToken> byId=locked.byId;
            PlanningResult planned=GeneralPlanner.plan(current,command,catalog,p,items);
            GeneralData.require(planned.status==PlanStatus.OK,"planner "+planned.status);
            Plan plan=planned.plan;
            for(ItemDelta d:plan.deltas) {
                JdbcItemRows.debit(c,d);
                advance(c,command.player,byId.get(d.before.id),GeneralSqlContract.itemImageHash(d.after));
            }
            advance(c,command.player,p.namespace,GeneralSqlContract.itemMembershipHash(plan.envelope.items));
            byte[] state=GeneralLegacyCodec.encodeCanonical(plan.next);
            update(c,"UPDATE plant_soldier_general SET sequence=?,payload=?,payloadHash=? WHERE playerId=? AND sequence=?",plan.next.sequence,state,GeneralSqlContract.sha256(state),command.player.value,current.sequence);
            update(c,"UPDATE general_anchor SET sequence=?,catalogHash=? WHERE playerId=? AND sequence=? AND state='CANONICAL'",plan.next.sequence,catalog.hash(),command.player.value,current.sequence);
            byte[] result=GeneralSqlContract.encodeEnvelope(plan.envelope);
            insertReceipt(c,command.player,command.soldierType,command.key.requestId(),GeneralSqlContract.utf8(command.identity.fingerprint()),command.identity,plan.next.soldier(command.soldierType).revision,"CORE_COMMITTED",result);
            update(c,"INSERT INTO general_outbox (playerId,sequence,eventKind,soldierType,requestId,payload,payloadHash,delivered) VALUES (?,?,'GENERAL_COMMITTED',?,?,?,?,0)",command.player.value,plan.next.sequence,command.soldierType,command.key.requestId(),result,GeneralSqlContract.sha256(result));
            update(c,"UPDATE general_prepared SET status='CONSUMED',terminalSoldier=?,terminalRequest=? WHERE id=? AND status='HOME_PREPARED'",command.soldierType,command.key.requestId(),p.id);
            return new CommitOutcome(CommitStatus.COMMITTED,plan.envelope,null,"acknowledged commit");
        }
        ,(u,d)->new CommitOutcome(u?CommitStatus.UNKNOWN:CommitStatus.REJECTED,null,null,d));
    }
    public RecoveryOutcome recover(final RequestKey key,final CommandIdentity identity) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(identity);
        return transaction(c-> {
            Anchor a=anchor(c,key.player,true);
            if(a.state.equals("INIT"))throw new IllegalArgumentException("not migrated; no coherent canonical absence proof");
            GeneralSnapshot current=canonical(c,key.player,a);
            Receipt old;
            try {
                old=receipt(c,key,identity);
            }
            catch(IllegalArgumentException e) {
                return new RecoveryOutcome(RecoveryStatus.CONFLICT,null,current,e.getMessage());
            }
            if(old==null) {
                proveAbsentAttempt(c,key,identity);
                return new RecoveryOutcome(RecoveryStatus.UNCOMMITTED,null,current,"absence with coherent original participant proof under primary lock");
            }
            return new RecoveryOutcome(old.legacy?RecoveryStatus.LEGACY_DUPLICATE:RecoveryStatus.COMMITTED,old.result,old.legacy?current:null,"durable receipt under primary lock");
        }
        ,(u,d)->new RecoveryOutcome(RecoveryStatus.UNKNOWN,null,null,d));
    }
}
