package core;

@FunctionalInterface
public interface EvalListener {
    void onEvalUpdate(boolean isWhite, double eval, int depth);
}
