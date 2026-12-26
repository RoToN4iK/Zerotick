import { TestBed } from '@angular/core/testing';
import { DamageType } from '../core/api/lots';
import { DamageDiagram } from './damage-diagram';
import { DAMAGE_LABELS } from './labels';

describe('DamageDiagram', () => {
  it.each(Object.keys(DAMAGE_LABELS) as DamageType[])('draws %s', async (damage) => {
    const fixture = TestBed.createComponent(DamageDiagram);
    fixture.componentRef.setInput('damage', damage);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.damage')?.childElementCount).toBeGreaterThan(0);
  });
});
