// Java takes a double; the alias hides that the declaration admits only text and a ResourceLocation.
type SampleFactor = string | ResourceLocation;

// java: example.Sample
interface Sample {
  scale(factor: SampleFactor): void;
  isOpen(): boolean;
}
