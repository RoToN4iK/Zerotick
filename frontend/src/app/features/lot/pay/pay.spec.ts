import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Pay } from './pay';

describe('Pay', () => {
  async function open() {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(Pay);
    fixture.componentRef.setInput('lotId', 7);
    fixture.componentRef.setInput('amount', 1200);
    const paid = vi.fn();
    fixture.componentInstance.paid.subscribe(paid);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const button = () => element.querySelector('button')!;

    function click() {
      button().click();
      fixture.detectChanges();
      return TestBed.inject(HttpTestingController).expectOne('/api/lots/7/pay');
    }

    async function settle() {
      await new Promise((resolve) => setTimeout(resolve));
      fixture.detectChanges();
      return element.textContent;
    }

    return { element, button, paid, click, settle };
  }

  it('says how much to pay', async () => {
    const { button, element } = await open();
    expect(button().textContent).toContain('Pay €1,200');
    expect(element.textContent).toContain('This frees €1,200 of your buying power');
  });

  it('pays for the lot', async () => {
    const { click, settle, paid } = await open();
    const request = click();
    expect(request.request.method).toBe('POST');
    expect(paid).not.toHaveBeenCalled();
    request.flush({});
    await settle();
    expect(paid).toHaveBeenCalledOnce();
  });

  it('cannot be pressed twice', async () => {
    const { click, settle, button } = await open();
    const request = click();
    expect(button().disabled).toBe(true);
    request.flush({});
    await settle();
    expect(button().disabled).toBe(false);
  });

  it('says when it did not work and lets the buyer try again', async () => {
    const { click, settle, button, paid, element } = await open();
    click().flush(null, { status: 500, statusText: 'Server Error' });
    expect(await settle()).toContain('Could not pay. Try again.');
    expect(paid).not.toHaveBeenCalled();
    expect(button().disabled).toBe(false);

    const again = click();
    expect(element.textContent).not.toContain('Could not pay');
    again.flush({});
  });
});
