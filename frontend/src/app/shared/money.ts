import { Pipe, PipeTransform } from '@angular/core';

const whole = new Intl.NumberFormat('en', {
  style: 'currency',
  currency: 'EUR',
  maximumFractionDigits: 0,
});
const withCents = new Intl.NumberFormat('en', { style: 'currency', currency: 'EUR' });

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(amount: number): string {
    return Number.isInteger(amount) ? whole.format(amount) : withCents.format(amount);
  }
}
