package dev.unlimitedvoid;
public final class ProgressionRulesCheck {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(ProgressionRules.level(-100)==1&&ProgressionRules.level(Integer.MAX_VALUE)==20,"bounded imported saves");
        for(int xp=0;xp<=800;xp++){
            check(ProgressionRules.level(xp)>=1&&ProgressionRules.level(xp)<=20,"bounded level");
            check(ProgressionRules.maximum(xp)>=100&&ProgressionRules.maximum(xp)<=195,"bounded energy");
            check(!ProgressionRules.unlocked(0,xp,0,0),"unawakened players cannot cast");
            for(int ability=0;ability<6;ability++){
                int path=ability<3||ability==4?1:2;
                check(!ProgressionRules.unlocked(3-path,xp,0,ability),"opposite path cannot use technique before awakening");
                check(ProgressionRules.cost(ability)>0&&ProgressionRules.cost(ability)<=ProgressionRules.maximum(xp),"costs fit available energy pool");
            }
        }
        check(!ProgressionRules.unlocked(1,119,0,1)&&ProgressionRules.unlocked(1,120,0,1),"red unlock boundary");
        check(!ProgressionRules.unlocked(1,279,0,2)&&ProgressionRules.unlocked(1,280,0,2),"purple unlock boundary");
        check(!ProgressionRules.unlocked(1,439,0,4)&&ProgressionRules.unlocked(1,440,0,4),"void unlock boundary");
        check(!ProgressionRules.unlocked(2,100000,15,5)&&ProgressionRules.unlocked(1,0,16,5),"shrine unlock uses fingers and ignores XP or Gojo awakening");
        check(!ProgressionRules.unlocked(2,100000,11,3)&&ProgressionRules.unlocked(0,0,12,3),"furnace unlock uses fingers");
        check(!ProgressionRules.unlocked(1,100000,20,6),"unknown ability denied");
        for (var ability : SukunaProgression.values())
            check(!ability.unlocked(ability.fingers() - 1) && ability.unlocked(ability.fingers()) && ability.unlocked(20),
                    "finger boundary for " + ability);
        System.out.println("Progression rules: "+checks+" checks PASS");
    }
}
