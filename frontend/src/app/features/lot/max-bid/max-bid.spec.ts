import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MaxBid } from './max-bid';

describe('MaxBid', () => {
  async function open() {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(MaxBid);
    fixture.componentRef.setInput('lotId', 7);
    const placed = vi.fn();
    fixture.componentInstance.placed.subscribe(placed);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const button = () => element.querySelector('button')!;

    function send(amount = '2000') {
      element.querySelector('input')!.value = amount;
      const submit = new Event('submit', { cancelable: true });
      element.querySelector('form')!.dispatchEvent(submit);
      fixture.detectChanges();
      expect(submit.defaultPrevented, 'the page must not reload').toBe(true);
      return TestBed.inject(HttpTestingController).expectOne('/api/lots/7/max-bids');
    }

    async function settle() {
      await new Promise((resolve) => setTimeout(resolve));
      fixture.detectChanges();
      return element.textContent!;
    }

    async function refuse(code: string | null) {
      send().flush(code && { code }, { status: code ? 409 : 502, statusText: 'Refused' });
      return settle();
    }

    const accept = (leading: boolean) => ({
      lotId: 7,
      maxAmount: 2000,
      status: leading ? 'ACTIVE' : 'OUTBID',
      currentBid: 1500,
      leading,
    });
    return { element, button, placed, send, settle, refuse, accept };
  }

  it('does not change the amount when the page is scrolled', async () => {
    const { element } = await open();
    const input = element.querySelector('input')!;
    document.body.append(element);
    input.focus();
    expect(document.activeElement).toBe(input);
    input.dispatchEvent(new WheelEvent('wheel', { bubbles: true }));
    expect(document.activeElement).not.toBe(input);
    element.remove();
  });

  it('sends the maximum as a number', async () => {
    const { send } = await open();
    const { request } = send('2000');
    expect(request.method).toBe('POST');
    expect(request.body).toEqual({ maxAmount: 2000 });
  });

  it('says how far it bids for you', async () => {
    const { send, settle, accept, placed } = await open();
    send().flush(accept(true));
    expect(await settle()).toContain('We bid for you up to €2,000');
    expect(placed).toHaveBeenCalledTimes(1);
  });

  it('says that somebody has a higher maximum', async () => {
    const { send, settle, accept, placed } = await open();
    send().flush(accept(false));
    const text = await settle();
    expect(text).toContain('Someone has a higher maximum');
    expect(text).not.toContain('We bid for you up to');
    expect(placed).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['BID_TOO_LOW', 'too low'],
    ['INSUFFICIENT_BUYING_POWER', 'buying power'],
    ['LOT_NOT_OPEN', 'closed'],
    [null, 'Could not place the bid'],
  ])('explains %s', async (code, words) => {
    const { refuse, placed, button } = await open();
    expect(await refuse(code)).toContain(words);
    expect(placed).not.toHaveBeenCalled();
    expect(button().disabled).toBe(false);
  });

  it('forgets the old answer on the next try', async () => {
    const { element, refuse, send, settle, accept } = await open();
    await refuse('BID_TOO_LOW');
    const request = send();
    expect(element.textContent).not.toContain('too low');
    request.flush(accept(true));
    await settle();
    send();
    expect(element.textContent).not.toContain('We bid for you up to');
  });

  it('does not allow a second click while waiting', async () => {
    const { button, send } = await open();
    send();
    expect(button().disabled).toBe(true);
  });
});
