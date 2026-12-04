package com.hawk.activity.type.impl.newYearStore.entity;

import com.hawk.activity.AchieveActivityEntity;
import com.hawk.activity.entity.IActivityEntity;
import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.serialize.string.SerializeHelper;
import org.hawk.annotation.IndexProp;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "activity_new_year_store")
public class NewYearStoreEntity extends AchieveActivityEntity implements IActivityDataEntity {

    @Id
    @GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
    @GeneratedValue(generator = "uuid")
    @IndexProp(id = 1)
    @Column(name = "id", unique = true, nullable = false)
    private String id;

    @IndexProp(id = 2)
    @Column(name = "playerId", nullable = false)
    private String playerId = null;

    @IndexProp(id = 3)
    @Column(name = "termId", nullable = false)
    private int termId;

    /**
     * 购物车
     */
    @IndexProp(id = 4)
    @Column(name = "shoppingCart", nullable = false, length = 1024)
    private String shoppingCart;

    /**
     * 购买记录
     */
    @IndexProp(id = 5)
    @Column(name = "purchaseHistory", nullable = false, length = 1024)
    private String purchaseHistory;

    @IndexProp(id = 6)
    @Column(name = "createTime", nullable = false)
    private long createTime;

    @IndexProp(id = 7)
    @Column(name = "updateTime", nullable = false)
    private long updateTime;

    @IndexProp(id = 8)
    @Column(name = "invalid", nullable = false)
    private boolean invalid;

    @Transient
    private Map<Integer, Integer> shoppingCartMap = new HashMap<>();
    @Transient
    private Map<Integer, Integer> purchaseHistoryMap = new HashMap<>();

    public NewYearStoreEntity() {
    }

    public NewYearStoreEntity(String playerId, int termId) {
        this.playerId = playerId;
        this.termId = termId;
        this.shoppingCart = "";
        this.purchaseHistory = "";
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public int getTermId() {
        return termId;
    }

    public void setTermId(int termId) {
        this.termId = termId;
    }

    public long getCreateTime() {
        return createTime;
    }

    public void setCreateTime(long createTime) {
        this.createTime = createTime;
    }

    public long getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(long updateTime) {
        this.updateTime = updateTime;
    }

    public boolean isInvalid() {
        return invalid;
    }

    public void setInvalid(boolean invalid) {
        this.invalid = invalid;
    }

    public String getShoppingCart() {
        return shoppingCart;
    }

    public void setShoppingCart(String shoppingCart) {
        this.shoppingCart = shoppingCart;
    }

    public String getPurchaseHistory() {
        return purchaseHistory;
    }

    public void setPurchaseHistory(String purchaseHistory) {
        this.purchaseHistory = purchaseHistory;
    }

    public Map<Integer, Integer> getShoppingCartMap() {
        return shoppingCartMap;
    }

    public Map<Integer, Integer> getPurchaseHistoryMap() {
        return purchaseHistoryMap;
    }

    @Override
    public void beforeWrite() {
        this.shoppingCart = SerializeHelper.mapToString(this.shoppingCartMap);
        this.purchaseHistory = SerializeHelper.mapToString(this.purchaseHistoryMap);
    }

    @Override
    public void afterRead() {
        this.shoppingCartMap = SerializeHelper.stringToMap(this.shoppingCart, Integer.class, Integer.class);
        this.purchaseHistoryMap = SerializeHelper.stringToMap(this.purchaseHistory, Integer.class, Integer.class);
    }

    @Override
    public String getPrimaryKey() {
        return this.id;
    }

    @Override
    public void setPrimaryKey(String primaryKey) {
        this.id = primaryKey;
    }
}