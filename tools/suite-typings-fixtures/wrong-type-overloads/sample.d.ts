// Each declaration takes the right parameter type of one Java overload and returns the other's: both wrong.
// java: example.Sample
interface Sample {
  get(key: string): string;
  get(index: number): number;
}
