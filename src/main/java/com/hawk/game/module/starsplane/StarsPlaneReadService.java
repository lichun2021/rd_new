package com.hawk.game.module.starsplane;

import java.util.*;
import com.hawk.game.entity.CustomDataEntity;
import com.hawk.game.protocol.StarsPlaneLocalV1.*;

/** Reads only the local SLF envelope; never creates or rewrites a legacy player's data. */
public final class StarsPlaneReadService {
    public static final String STORAGE_KEY="stars_plane_local_v1";
    private StarsPlaneReadService(){}
    public static StoredState read(Collection<CustomDataEntity> rows,String owner,StarsPlaneState model){
        CustomDataEntity found=null;
        for(CustomDataEntity e:rows)if(STORAGE_KEY.equals(e.getType())){
            if(found!=null||e.isInvalid()||!owner.equals(e.getPlayerId())||e.getValue()!=StarsPlaneState.VERSION)
                throw new IllegalArgumentException("invalid SLF storage identity/version");
            found=e;
        }
        if(found==null)return model.initial();
        String raw=found.getArg();
        if(raw==null||raw.isEmpty()||raw.length()>((StarsPlaneState.MAX_BYTES+2)/3)*4)
            throw new IllegalArgumentException("invalid SLF storage length");
        byte[] bytes=Base64.getDecoder().decode(raw);
        if(!Base64.getEncoder().encodeToString(bytes).equals(raw))throw new IllegalArgumentException("noncanonical SLF storage");
        return model.decode(bytes);
    }
    public static Sync reply(StarsPlaneRules rules,StoredState stored,int baseLevel,String requestId){
        // Remains false until a reviewed atomic inventory+state writer is connected.
        Sync.Builder reply=Sync.newBuilder().setSchemaVersion(1).setResult(Result.STORAGE_UNAVAILABLE)
            .setAvailable(false).setBaseUnlocked(rules.baseUnlocked(baseLevel)).setState(stored.getState());
        if(requestId!=null&&requestId.matches("[A-Za-z0-9_-]{1,64}"))reply.setRequestId(requestId);
        return reply.build();
    }
}
