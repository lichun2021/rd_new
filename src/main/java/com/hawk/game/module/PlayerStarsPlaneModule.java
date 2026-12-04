package com.hawk.game.module;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.config.HawkConfigManager;
import org.hawk.net.protocol.HawkProtocol;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.hawk.game.player.Player;
import com.hawk.game.player.PlayerModule;
import com.hawk.game.module.starsplane.*;
import com.hawk.game.protocol.StarsPlaneLocalV1.*;

/** Local v1 handshake. Old clients receive no unsolicited unknown protocol. */
public final class PlayerStarsPlaneModule extends PlayerModule {
    private static final Logger LOG=LoggerFactory.getLogger("Server");
    public PlayerStarsPlaneModule(Player player){super(player);}
    @ProtocolHandler(code=WireCode.STARS_LOCAL_QUERY_C_VALUE)
    public boolean query(HawkProtocol protocol){
        Query request=protocol.parseProtocol(Query.getDefaultInstance());
        if(request.getSchemaVersion()!=1){sendUnavailable(Result.INVALID_REQUEST);return true;}
        sync(null);return true;
    }
    @ProtocolHandler(code=WireCode.STARS_LOCAL_MUTATE_C_VALUE)
    public boolean mutate(HawkProtocol protocol){
        Command request=protocol.parseProtocol(Command.getDefaultInstance());
        // Hard write gate: no material deductions and no pretend in-memory success.
        sync(request.getRequestId());return true;
    }
    private void sync(String requestId){
        try{
            StarsPlaneRules rules=StarsPlaneRules.load(HawkConfigManager.getInstance());
            StarsPlaneState model=new StarsPlaneState(rules);
            StoredState stored=StarsPlaneReadService.read(player.getData().getCustomDataEntities(),player.getId(),model);
            player.sendProtocol(HawkProtocol.valueOf(WireCode.STARS_LOCAL_SYNC_S_VALUE,
                StarsPlaneReadService.reply(rules,stored,player.getCityLevel(),requestId).toBuilder()));
        }catch(RuntimeException e){
            LOG.error("SLF local state unavailable for player {}",player.getId(),e);sendUnavailable(Result.STORAGE_UNAVAILABLE);
        }
    }
    private void sendUnavailable(Result result){
        player.sendProtocol(HawkProtocol.valueOf(WireCode.STARS_LOCAL_SYNC_S_VALUE,
            Sync.newBuilder().setSchemaVersion(1).setResult(result).setAvailable(false).setBaseUnlocked(false)));
    }
}
