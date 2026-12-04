package io.github.adbguard.tv;
public class PolicyTest {
    private static void expect(RepairPolicy.Action wanted, boolean listening, int setting, int attempts) {
        RepairPolicy.Action got = RepairPolicy.decide(listening,setting,attempts);
        if (wanted != got) throw new AssertionError(wanted+" != "+got);
    }
    public static void main(String[] args) {
        expect(RepairPolicy.Action.HEALTHY,true,1,0);
        expect(RepairPolicy.Action.HEALTHY,true,1,3);
        expect(RepairPolicy.Action.ENABLE,false,0,0);
        expect(RepairPolicy.Action.ENABLE,false,-1,1);
        expect(RepairPolicy.Action.CYCLE,false,1,0);
        expect(RepairPolicy.Action.CYCLE,false,1,2);
        expect(RepairPolicy.Action.EXHAUSTED,false,1,3);
        expect(RepairPolicy.Action.EXHAUSTED,false,0,3);
        System.out.println("8 policy checks passed");
    }
}
