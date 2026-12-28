import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { BidButton } from './bid-button';

describe('BidButton', () => {
  async function open(leading = false) {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(BidButton);
    const set = (name: string, value: unknown) => fixture.componentRef.setInput(name, value);
    set('laneId', 5);
    set('lotId', 7);
    set('nextBid', 1150);
    set('leading', leading);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const button = () => element.querySelector<HTMLButtonElement>('.btn-primary')!;

    function click() {
      button().click();
      fixture.detectChanges();
      return TestBed.inject(HttpTestingController).expectOne('/api/lanes/5/lots/7/bids');
    }

    async function settle() {
      await new Promise((resolve) => setTimeout(resolve));
      fixture.detectChanges();
      return element.textContent;
    }

    async function refuse(code: string | null) {
      click().flush(code && { code }, { status: code ? 409 : 502, statusText: 'Refused' });
      return settle();
    }

    return { fixture, element, button, set, click, settle, refuse };
  }

  it('offers the next bid', async () => {
    const { fixture, button, set } = await open();
    expect(button().textContent).toContain('Bid €1,150');
    set('nextBid', 1200);
    await fixture.whenStable();
    expect(button().textContent).toContain('Bid €1,200');
  });

  it('places the bid', async () => {
    const { click } = await open();
    const { request } = click();
    expect(request.method).toBe('POST');
    expect(request.body).toEqual({ amount: 1150 });
  });

  it('cannot be pressed twice', async () => {
    const { button, click, settle } = await open();
    const request = click();
    expect(button().disabled).toBe(true);
    request.flush({});
    await settle();
    expect(button().disabled).toBe(false);
  });

  it('cannot be pressed by the leader', async () => {
    const { button } = await open(true);
    expect(button().disabled).toBe(true);
  });

  it.each([
    ['BID_TOO_LOW', 'Somebody was faster. Check the new price.'],
    ['INSUFFICIENT_BUYING_POWER', 'You do not have enough buying power.'],
    ['LANE_PAUSED', 'The auction is paused.'],
    ['LOT_NOT_LIVE', 'Bidding on this lot is closed.'],
    [null, 'Could not place the bid. Try again.'],
  ])('explains the refusal %s', async (code, text) => {
    const { button, refuse } = await open();
    expect(await refuse(code)).toContain(text);
    expect(button().disabled).toBe(false);
  });

  it('forgets the old error', async () => {
    const { element, click, settle, refuse } = await open();
    await refuse('BID_TOO_LOW');
    const again = click();
    expect(element.textContent).not.toContain('Somebody was faster');
    again.flush({});
    expect(await settle()).not.toContain('Somebody was faster');
  });
});
