export function bidStep(price: number): number {
  if (price < 1000) return 25;
  if (price < 5000) return 50;
  if (price < 15000) return 100;
  return 250;
}
