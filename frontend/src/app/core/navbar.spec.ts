import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Navbar } from './navbar';

describe('Navbar theme', () => {
  const theme = () => document.documentElement.getAttribute('data-bs-theme');

  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-bs-theme');
  });

  async function open() {
    const fixture = TestBed.createComponent(Navbar);
    await fixture.whenStable();
    const click = async () => {
      const button = fixture.nativeElement.querySelector('button');
      expect(button, 'a button in the navbar').not.toBeNull();
      button.click();
      await fixture.whenStable();
    };
    return { fixture, click };
  }

  it('is light at first', async () => {
    await open();
    expect(theme()).toBe('light');
  });

  it('switches to dark and back', async () => {
    const { click } = await open();
    await click();
    expect(theme()).toBe('dark');
    await click();
    expect(theme()).toBe('light');
  });

  it('remembers the choice', async () => {
    const { fixture, click } = await open();
    await click();
    fixture.destroy();
    document.documentElement.removeAttribute('data-bs-theme');

    await open();
    expect(theme()).toBe('dark');
  });
});
