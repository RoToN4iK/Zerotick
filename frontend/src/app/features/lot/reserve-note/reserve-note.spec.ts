import { TestBed } from '@angular/core/testing';
import { LotStatus } from '../../../core/api/lots';
import { ReserveNote } from './reserve-note';

describe('ReserveNote', () => {
  async function render(status: LotStatus, reserveMet: boolean | null) {
    const fixture = TestBed.createComponent(ReserveNote);
    fixture.componentRef.setInput('status', status);
    fixture.componentRef.setInput('reserveMet', reserveMet);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent!.trim();
  }

  it.each<LotStatus>(['LISTED', 'PRE_BIDDING', 'LIVE'])(
    'explains the reserve when %s',
    async (s) => {
      expect(await render(s, false)).toMatch(/Reserve not met.*price goes straight/s);
      expect(await render(s, true)).toMatch(/Reserve met.*highest bidder wins/s);
      expect(await render(s, null)).toMatch(/No reserve.*whatever the price/s);
    },
  );

  it('says that the seller decides', async () => {
    expect(await render('ON_APPROVAL', false)).toContain('The seller is deciding');
  });

  it.each<LotStatus>(['SOLD', 'PAID', 'NOT_SOLD'])('is silent when %s', async (s) => {
    expect(await render(s, true)).toBe('');
  });
});
