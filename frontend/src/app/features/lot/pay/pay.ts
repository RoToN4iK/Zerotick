import { Component, inject, input, output, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { MoneyPipe } from '../../../shared/money';

@Component({
  imports: [MoneyPipe],
  selector: 'app-pay',
  templateUrl: './pay.html',
  styleUrl: './pay.scss',
})
export class Pay {
  private readonly http = inject(HttpClient);

  readonly lotId = input.required<number>();
  readonly amount = input.required<number>();
  readonly paid = output<void>();

  protected readonly failed = signal(false);
  protected readonly sending = signal(false);

  protected async pay() {
    this.failed.set(false);
    this.sending.set(true);

    try {
      await firstValueFrom(this.http.post(`/api/lots/${this.lotId()}/pay`, null));
      this.paid.emit();
    } catch (e) {
      this.failed.set(true);
    } finally {
      this.sending.set(false);
    }
  }
}
