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

    const step = (label: string) => {
      const found = element.querySelector<HTMLButtonElement>(`[aria-label="${label}"]`);
      expect(found, `a button "${label}"`).not.toBeNull();
      return found!;
    };
    const press = async (label: string) => {
      step(label).click();
      await fixture.whenStable();
    };

    return { fixture, element, button, set, click, settle, refuse, step, press };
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

  describe('minus and plus', () => {
    it('raises and lowers the bid by one step', async () => {
      const { button, press } = await open();
      await press('Raise the bid');
      await press('Raise the bid');
      expect(button().textContent).toContain('Bid €1,250');
      await press('Lower the bid');
      expect(button().textContent).toContain('Bid €1,200');
    });

    it('never goes below the next bid', async () => {
      const { button, step, press } = await open();
      expect(step('Lower the bid').disabled).toBe(true);
      await press('Raise the bid');
      expect(step('Lower the bid').disabled).toBe(false);
      await press('Lower the bid');
      expect(button().textContent).toContain('Bid €1,150');
      expect(step('Lower the bid').disabled).toBe(true);
    });

    it('sends the raised bid', async () => {
      const { click, press } = await open();
      await press('Raise the bid');
      expect(click().request.body).toEqual({ amount: 1200 });
    });

    it('keeps the raised bid while other people bid less', async () => {
      const { fixture, button, set, step, press } = await open();
      await press('Raise the bid');
      await press('Raise the bid');
      set('nextBid', 1200);
      await fixture.whenStable();
      expect(button().textContent).toContain('Bid €1,250');
      set('nextBid', 1250);
      await fixture.whenStable();
      expect(button().textContent).toContain('Bid €1,250');
      expect(step('Lower the bid').disabled).toBe(true);
    });

    it('starts from the next bid again with another car', async () => {
      const { fixture, button, set, press } = await open();
      await press('Raise the bid');
      set('lotId', 8);
      set('nextBid', 700);
      await fixture.whenStable();
      expect(button().textContent).toContain('Bid €700');
    });

    it('follows the next bid when the price overtakes it', async () => {
      const { fixture, button, set, press } = await open();
      await press('Raise the bid');
      set('nextBid', 1400);
      await fixture.whenStable();
      expect(button().textContent).toContain('Bid €1,400');
    });

    it.each([
      [500, '€525'],
      [4900, '€4,950'],
      [5000, '€5,100'],
      [15000, '€15,250'],
    ])('steps from %s to %s', async (nextBid, raised) => {
      const { fixture, button, set, press } = await open();
      set('lotId', 8);
      set('nextBid', nextBid);
      await fixture.whenStable();
      await press('Raise the bid');
      expect(button().textContent).toContain(`Bid ${raised}`);
    });

    it('waits while the buyer leads', async () => {
      const { step } = await open(true);
      expect(step('Raise the bid').disabled).toBe(true);
      expect(step('Lower the bid').disabled).toBe(true);
    });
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
