package com.hawk.game.module.plantsoldier.strengthen.general;

/** Blocks the complete write callback before state access, material debit or side effects. */
public final class GeneralWriteGate {
    private final boolean configEnabled, backendReady;
    public GeneralWriteGate(boolean configEnabled,boolean backendReady) {this.configEnabled=configEnabled;this.backendReady=backendReady;}
    public boolean allowsExchange(GeneralState from,GeneralState to){
        if(from==null || to==null)return false;
        return isAvailable() || (!hasProgress(from) && !hasProgress(to));
    }
    private static boolean hasProgress(GeneralState state){
        if(state.isUnlock())return true;
        for(int level:state.getLevels())if(level!=0)return true;
        return false;
    }
    public boolean isAvailable(){return configEnabled && backendReady;}
    public boolean dispatch(Runnable write,Runnable unavailable) {
        if(!isAvailable()){unavailable.run();return false;}
        write.run();return true;
    }
}
