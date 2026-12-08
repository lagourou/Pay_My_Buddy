import { addDays, initials, isoDate, parseIsoDate, paymentFee } from './labels';

describe('labels (fonctions d’affichage)', () => {
  it('calcule les frais de 0,5 % au centime près, comme le serveur (arrondi HALF_UP)', () => {
    expect(paymentFee(40)).toBe(0.2);
    expect(paymentFee(33.33)).toBe(0.17); // 0,16665 -> 0,17
    expect(paymentFee(10)).toBe(0.05);
    expect(paymentFee(0.99)).toBe(0); // 0,00495 -> 0,00
    expect(paymentFee(1)).toBe(0.01); // 0,005 -> 0,01
  });

  it('donne les initiales (2 au maximum)', () => {
    expect(initials('Alice Martin')).toBe('AM');
    expect(initials('chloé')).toBe('C');
    expect(initials('Jean Paul Sartre')).toBe('JP');
  });

  it('convertit les dates sans décalage de fuseau horaire', () => {
    const date = parseIsoDate('2026-03-10');
    expect(date.getDate()).toBe(10);
    expect(isoDate(date)).toBe('2026-03-10');
    expect(isoDate(addDays(date, 30))).toBe('2026-04-09');
    expect(isoDate(addDays(parseIsoDate('2026-12-31'), 1))).toBe('2027-01-01');
  });
});
