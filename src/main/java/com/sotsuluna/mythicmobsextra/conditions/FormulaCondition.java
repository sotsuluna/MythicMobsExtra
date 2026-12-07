package com.sotsuluna.mythicmobsextra.conditions;

import com.sotsuluna.mythicmobsextra.math.FormulaResolver;
import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;

/**
 * mme:formula{a="<target.hp>";op="<";b="<target.maxhp> * 0.5"}
 */
public class FormulaCondition implements IEntityCondition {

    private final String leftFormula;
    private final String op;
    private final String rightFormula;

    public FormulaCondition(MythicLineConfig mlc) {
        this.leftFormula = mlc.getString(new String[]{"a", "left"}, "0");
        this.op = mlc.getString(new String[]{"op", "operator"}, "==");
        this.rightFormula = mlc.getString(new String[]{"b", "right"}, "0");
    }

    @Override
    public boolean check(AbstractEntity target) {
        double left = FormulaResolver.eval(leftFormula, null, target, 0.0);
        double right = FormulaResolver.eval(rightFormula, null, target, 0.0);
        return ConditionCompareHelper.compareOp(left, op, right);
    }
}
