package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.util.*;
import java.math.BigInteger;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralData.*;
/** Strict JSON reader; generic values only, with duplicate detection before insertion.
* Unknown extension bytes survive in MigrationBundle.rawSource, never as polymorphic objects. */
public final class GeneralLegacyCodec {
    private GeneralLegacyCodec() {
    }
    public static MigrationBundle decodeLegacy(byte[] utf8) {
        GeneralData.require(utf8==null||utf8.length<=GeneralSqlContract.MAX_LEGACY_BYTES,"legacy parser budget");
        byte[] raw=utf8==null?new byte[0]:utf8.clone();
        String text=GeneralSqlContract.strictUtf8(raw);
        boolean empty=true;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(c!=' '&&c!='\r'&&c!='\n'&&c!='\t') {
                empty=false;
                break;
            }
        }
        if(empty)return new MigrationBundle(zeros(),utf8==null?SourceKind.NULL:SourceKind.EMPTY,raw,Collections.<ImportedReceipt>emptyList());
        List<?> a=array(new Parser(text).parse());
        GeneralData.require(a.size()==8,"eight soldiers");
        List<SoldierSnapshot> states=new ArrayList<SoldierSnapshot>();
        List<ImportedReceipt> receipts=new ArrayList<ImportedReceipt>();
        for(Object o:a) {
            Map<String,Object> m=object(o);
            SoldierSnapshot s=state(m,false);
            states.add(s);
            Object r=m.get("receipts");
            if(r!=null) {
                Map<String,Object> rs=object(r);
                GeneralData.require(rs.size()<=64,"receipt capacity");
                TreeMap<String,Object> sorted=new TreeMap<String,Object>(rs);
                for(Map.Entry<String,Object> e:sorted.entrySet()) {
                    GeneralSqlContract.requestBytes(e.getKey());
                    GeneralData.require(e.getValue() instanceof String,"receipt string");
                    String fp=(String)e.getValue();
                    CommandIdentity identity=receiptIdentity(s.soldierType,fp);
                    GeneralData.require(identity.expectedRevision<s.revision,"receipt revision");
                    receipts.add(new ImportedReceipt(s.soldierType,e.getKey(),fp,identity));
                }
            }
        }
        GeneralSnapshot snapshot=new GeneralSnapshot(0,states);
        receipts.sort((a1,b1)-> {
            int c=Integer.compare(a1.soldierType,b1.soldierType);
            return c!=0?c:GeneralSqlContract.compareBytes(a1.requestId(),b1.requestId());
        });
        return new MigrationBundle(snapshot,SourceKind.JSON,raw,receipts);
    }
    static CommandIdentity receiptIdentity(int soldier,String fp) {
        GeneralData.require(fp.matches("U:[0-9]{1,19}|P:[0-9]{1,19}:[0-9]{7}:[0-9]{1,3}"),"receipt fingerprint");
        String[] p=fp.split(":");
        long expected=decimal(p[1],Long.MAX_VALUE,"receipt expected");
        if(p[0].equals("U"))return new CommandIdentity(Action.UNLOCK,expected,0,0);
        int cfg=(int)decimal(p[2],Integer.MAX_VALUE,"receipt cfg"),count=(int)decimal(p[3],100,"receipt count");
        boolean valid=false;
        for(int g=1;g<=5;g++)if(cfg>=GeneralSqlContract.cfgId(soldier,g,0)&&cfg<GeneralSqlContract.cfgId(soldier,g,100))valid=true;
        GeneralData.require(valid&&count>=1,"receipt payload");
        return new CommandIdentity(Action.UPGRADE,expected,cfg,count);
    }
    static Object parseStrictJson(byte[] bytes,int maxBytes) {
        GeneralData.require(bytes!=null&&bytes.length<=maxBytes,"source JSON budget");
        return new Parser(GeneralSqlContract.strictUtf8(bytes)).parse();
    }
    private static GeneralSnapshot zeros() {
        List<SoldierSnapshot>a=new ArrayList<SoldierSnapshot>();
        for(int s=1;s<=8;s++)a.add(new SoldierSnapshot(s,false,new int[5],0));
        return new GeneralSnapshot(0,a);
    }
    private static SoldierSnapshot state(Map<String,Object> m,boolean canonical) {
        if(canonical)keys(m,"soldierType","unlock","levels","revision");
        int soldier=(int)integer(m.get("soldierType"),8,"soldierType");
        GeneralData.require(m.get("unlock") instanceof Boolean,"unlock boolean");
        List<?> ls=array(m.get("levels"));
        GeneralData.require(ls.size()==5,"five levels");
        int[] levels=new int[5];
        for(int i=0;i<5;i++)levels[i]=(int)integer(ls.get(i),100,"level");
        return new SoldierSnapshot(soldier,(Boolean)m.get("unlock"),levels,integer(m.get("revision"),Long.MAX_VALUE,"revision"));
    }
    public static byte[] encodeCanonical(GeneralSnapshot snapshot) {
        Objects.requireNonNull(snapshot);
        StringBuilder b=new StringBuilder("{\"schemaVersion\":1,\"sequence\":").append(snapshot.sequence).append(",\"soldiers\":[");
        for(SoldierSnapshot s:snapshot.soldiers) {
            if(s.soldierType>1)b.append(',');
            b.append("{\"soldierType\":").append(s.soldierType).append(",\"unlock\":").append(s.unlocked).append(",\"levels\":[");
            for(int g=1;g<=5;g++) {
                if(g>1)b.append(',');
                b.append(s.level(g));
            }
            b.append("],\"revision\":").append(s.revision).append('}');
        }
        byte[] bytes=GeneralSqlContract.utf8(b.append("]}").toString());
        GeneralData.require(bytes.length<=GeneralSqlContract.MAX_CANONICAL_BYTES,"canonical budget");
        return bytes;
    }
    public static GeneralSnapshot decodeCanonical(byte[] utf8) {
        GeneralData.require(utf8!=null&&utf8.length<=GeneralSqlContract.MAX_CANONICAL_BYTES,"canonical budget");
        Map<String,Object> m=object(new Parser(GeneralSqlContract.strictUtf8(utf8)).parse());
        keys(m,"schemaVersion","sequence","soldiers");
        GeneralData.require(integer(m.get("schemaVersion"),Integer.MAX_VALUE,"schemaVersion")==GeneralSqlContract.SCHEMA_VERSION,"schema version");
        List<SoldierSnapshot>s=new ArrayList<SoldierSnapshot>();
        for(Object o:array(m.get("soldiers")))s.add(state(object(o),true));
        return new GeneralSnapshot(integer(m.get("sequence"),Long.MAX_VALUE,"sequence"),s);
    }
    private static void keys(Map<String,Object> m,String...keys) {
        GeneralData.require(m.keySet().equals(new HashSet<String>(Arrays.asList(keys))),"canonical fields");
    }
    static Map<String,Object> object(Object o) {
        GeneralData.require(o instanceof Map,"JSON object");
        Map<String,Object> fields=new LinkedHashMap<String,Object>();
        for(Map.Entry<?,?> e:((Map<?,?>)o).entrySet()) {
            GeneralData.require(e.getKey() instanceof String,"JSON object key");
            fields.put((String)e.getKey(),e.getValue());
        }
        return fields;
    }
    static List<?> array(Object o) {
        GeneralData.require(o instanceof List,"JSON array");
        return (List<?>)o;
    }
    private static final class NumberToken {
        final String value;
        NumberToken(String value) {
            this.value=value;
        }
    }
    static long integer(Object o,long max,String name) {
        GeneralData.require(o instanceof NumberToken,"integer "+name);
        String v=((NumberToken)o).value;
        GeneralData.require(v.matches("[0-9]+"),"integral "+name);
        return decimal(v,max,name);
    }
    static long decimal(String value,long max,String name) {
        GeneralData.require(value.length()<=19,"integer digit budget "+name);
        BigInteger n=new BigInteger(value);
        GeneralData.require(n.signum()>=0&&n.compareTo(BigInteger.valueOf(max))<=0,"range "+name);
        return n.longValue();
    }
    /** Depth is an authored resource bound, not a claim about legacy business validity. */
    private static final class Parser {
        final String text;
        int pos;
        Parser(String text) {
            this.text=text;
        }
        Object parse() {
            Object value=value(0);
            space();
            GeneralData.require(pos==text.length(),"JSON trailing input");
            return value;
        }
        void space() {
            while(pos<text.length()&&(text.charAt(pos)==' '||text.charAt(pos)=='\r'||text.charAt(pos)=='\n'||text.charAt(pos)=='\t'))pos++;
        }
        boolean take(char c) {
            space();
            if(pos<text.length()&&text.charAt(pos)==c) {
                pos++;
                return true;
            }
            return false;
        }
        void need(char c) {
            GeneralData.require(take(c),"JSON expected "+c);
        }
        Object value(int depth) {
            GeneralData.require(depth<=GeneralSqlContract.MAX_JSON_DEPTH,"JSON depth budget");
            space();
            GeneralData.require(pos<text.length(),"JSON incomplete");
            char c=text.charAt(pos);
            if(c=='{') {
                pos++;
                Map<String,Object> m=new LinkedHashMap<String,Object>();
                if(take('}'))return m;
                do {
                    space();
                    String key=string();
                    need(':');
                    GeneralData.require(!m.containsKey(key),"duplicate JSON key");
                    Object v=value(depth+1);
                    m.put(key,v);
                }
                while(take(','));
                need('}');
                return m;
            }
            if(c=='[') {
                pos++;
                List<Object>a=new ArrayList<Object>();
                if(take(']'))return a;
                do {
                    a.add(value(depth+1));
                }
                while(take(','));
                need(']');
                return a;
            }
            if(c=='"')return string();
            if(c=='t') {
                literal("true");
                return Boolean.TRUE;
            }
            if(c=='f') {
                literal("false");
                return Boolean.FALSE;
            }
            if(c=='n') {
                literal("null");
                return null;
            }
            int start=pos;
            if(c=='-')pos++;
            GeneralData.require(pos<text.length(),"JSON number");
            if(text.charAt(pos)=='0')pos++;
            else {
                GeneralData.require(text.charAt(pos)>='1'&&text.charAt(pos)<='9',"JSON number");
                digits();
            }
            if(pos<text.length()&&text.charAt(pos)=='.') {
                pos++;
                int p=pos;
                digits();
                GeneralData.require(pos>p,"JSON fraction");
            }
            if(pos<text.length()&&(text.charAt(pos)=='e'||text.charAt(pos)=='E')) {
                pos++;
                if(pos<text.length()&&(text.charAt(pos)=='+'||text.charAt(pos)=='-'))pos++;
                int p=pos;
                digits();
                GeneralData.require(pos>p,"JSON exponent");
            }
            return new NumberToken(text.substring(start,pos));
        }
        void digits() {
            while(pos<text.length()&&text.charAt(pos)>='0'&&text.charAt(pos)<='9')pos++;
        }
        void literal(String value) {
            GeneralData.require(text.startsWith(value,pos),"JSON literal");
            pos+=value.length();
        }
        String string() {
            GeneralData.require(pos<text.length()&&text.charAt(pos++)=='"',"JSON string");
            StringBuilder b=new StringBuilder();
            while(pos<text.length()) {
                char c=text.charAt(pos++);
                if(c=='"') {
                    String s=b.toString();
                    GeneralSqlContract.utf8(s);
                    return s;
                }
                GeneralData.require(c>=32,"JSON control character");
                if(c!='\\') {
                    b.append(c);
                    continue;
                }
                GeneralData.require(pos<text.length(),"JSON escape");
                char e=text.charAt(pos++);
                switch(e) {
                    case '"':case '\\':case '/':b.append(e);
                    break;
                    case 'b':b.append('\b');
                    break;
                    case 'f':b.append('\f');
                    break;
                    case 'n':b.append('\n');
                    break;
                    case 'r':b.append('\r');
                    break;
                    case 't':b.append('\t');
                    break;
                    case 'u':GeneralData.require(pos+4<=text.length(),"JSON unicode escape");
                    int code=0;
                    for(int k=0;k<4;k++) {
                        char h=text.charAt(pos++);
                        int n=h>='0'&&h<='9'?h-'0':h>='a'&&h<='f'?h-'a'+10:h>='A'&&h<='F'?h-'A'+10:-1;
                        GeneralData.require(n>=0,"JSON unicode hex");
                        code=(code<<4)|n;
                    }
                    b.append((char)code);
                    break;
                    default:throw new IllegalArgumentException("JSON escape");
                }
            }
            throw new IllegalArgumentException("JSON unterminated string");
        }
    }
}
