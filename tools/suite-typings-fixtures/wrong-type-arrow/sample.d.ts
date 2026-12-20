// Java takes a double; the declaration takes a function, whose return type must not count as the parameter's.
// java: example.Sample
interface Sample {
  scale(factor: () => number): void;
}
