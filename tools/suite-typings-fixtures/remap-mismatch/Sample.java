package example;

public final class Sample {
    @RemapForJS("renamed")
    public int original() {
        return 1;
    }
}
