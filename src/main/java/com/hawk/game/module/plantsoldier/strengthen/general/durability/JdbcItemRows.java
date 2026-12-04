package com.hawk.game.module.plantsoldier.strengthen.general.durability;
import java.sql.*;
import java.util.*;
import com.hawk.game.module.plantsoldier.strengthen.general.durability.GeneralData.*;
/** Fixed legacy Item participant. It never obtains a connection or deletes/creates stacks. */
public final class JdbcItemRows {
    private JdbcItemRows() {
    }
    public static List<ItemStack> lock(Connection c,PlayerKey player) throws SQLException {
        List<ItemStack> rows=new ArrayList<ItemStack>();
        try(PreparedStatement s=c.prepareStatement("SELECT id,playerId,itemId,itemCount,isNew,createTime,updateTime,invalid FROM item WHERE playerId=? AND itemId IN (21065001,21065002) ORDER BY BINARY id FOR UPDATE")) {
            s.setString(1,player.value);
            try(ResultSet r=s.executeQuery()) {
                while(r.next()) {
                    String owner=r.getString("playerId");
                    GeneralData.require(owner!=null&&owner.equals(player.value),"Item exact owner");
                    int isNew=r.getInt("isNew"),invalid=r.getInt("invalid");
                    GeneralData.require((isNew==0||isNew==1)&&(invalid==0||invalid==1),"Item persisted boolean");
                    rows.add(new ItemStack(r.getString("id"),new PlayerKey(owner),r.getInt("itemId"),r.getInt("itemCount"),isNew==1,r.getLong("createTime"),r.getLong("updateTime"),invalid==1));
                }
            }
        }
        return Collections.unmodifiableList(rows);
    }
    public static void debit(Connection c,ItemDelta d) throws SQLException {
        ItemStack b=d.before,a=d.after;
        try(PreparedStatement s=c.prepareStatement("UPDATE item SET itemCount=?,updateTime=? WHERE id=? AND BINARY id=BINARY ? AND playerId=? AND BINARY playerId=BINARY ? AND itemId=? AND itemCount=? AND isNew=? AND createTime=? AND updateTime=? AND invalid=0")) {
            s.setInt(1,a.count);
            s.setLong(2,a.updateTime);
            s.setString(3,b.id);
            s.setString(4,b.id);
            s.setString(5,b.player.value);
            s.setString(6,b.player.value);
            s.setInt(7,b.itemId);
            s.setInt(8,b.count);
            s.setInt(9,b.isNew?1:0);
            s.setLong(10,b.createTime);
            s.setLong(11,b.updateTime);
            GeneralData.require(s.executeUpdate()==1,"Item debit affected rows");
        }
    }
}
