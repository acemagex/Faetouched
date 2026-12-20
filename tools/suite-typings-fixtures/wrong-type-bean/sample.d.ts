// The getter is declared right; the bean property Rhino derives from it is declared as text.
// java: example.Sample
interface Sample {
  readonly count: string;
  getCount(): number;
}
