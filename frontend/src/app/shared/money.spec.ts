import { MoneyPipe } from './money';

describe('MoneyPipe', () => {
  const money = new MoneyPipe();

  it('hides empty cents', () => {
    expect(money.transform(4800)).toBe('€4,800');
  });

  it('keeps real cents', () => {
    expect(money.transform(725.5)).toBe('€725.50');
  });
});
