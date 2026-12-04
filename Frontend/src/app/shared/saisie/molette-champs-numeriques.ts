import { DOCUMENT } from '@angular/common';
import { APP_INITIALIZER, inject, NgZone, Provider } from '@angular/core';

/**
 * La molette ne modifie jamais un montant saisi. Sur un `<input type="number">` actif, le navigateur ajoute ou retire
 * un pas à chaque cran (3000 devient 2999,99 en faisant défiler la page) : le champ perd le focus avant que le
 * navigateur n'applique le pas, et la page défile normalement. Règle unique pour toute l'application.
 */
export function protegerChampsNumeriques(document: Document): void {
  document.addEventListener('wheel', event => {
    const cible = event.target;
    if (cible instanceof HTMLInputElement && cible.type === 'number' && cible === document.activeElement) cible.blur();
  }, { capture: true, passive: true });
}

export function provideMoletteSansEffetSurLesMontants(): Provider {
  return {
    provide: APP_INITIALIZER,
    multi: true,
    useFactory: () => {
      const document = inject(DOCUMENT);
      const zone = inject(NgZone);
      return () => zone.runOutsideAngular(() => protegerChampsNumeriques(document));
    },
  };
}
