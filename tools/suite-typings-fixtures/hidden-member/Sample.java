package example;

public final class Sample {
    public int visible() {
        return 1;
    }

    @HideFromJS
    public int secret() {
        return 2;
    }
}
