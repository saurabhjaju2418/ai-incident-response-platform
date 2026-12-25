import { t, type Lang } from './i18n';

// Plain-English Help / About / How-it-works for non-technical readers.
// Uses the existing glass surface classes (bg-slate-900 is mapped to liquid
// glass in liquid-glass.css) so every theme (Beacon / Dark / System / Day)
// and gem theme applies unchanged. All text goes through i18n: English is
// the default and other languages fall back to English until translated.
export default function HelpSection({ lang }: { lang: Lang }) {
  const steps = ['helpStep1', 'helpStep2', 'helpStep3', 'helpStep4', 'helpStep5', 'helpStep6'];
  return (
    <section id="help" aria-label={t(lang, 'helpTitle')}
      className="bg-slate-900 border border-slate-700 rounded-xl p-5 mt-6 w-full text-left">
      <details>
        <summary className="text-xl font-bold cursor-pointer">{t(lang, 'helpTitle')}</summary>
        <div className="grid gap-4 mt-3 text-sm leading-relaxed">
          <p>{t(lang, 'helpWhat')}</p>
          <p>{t(lang, 'helpWho')}</p>
          <div>
            <h3 className="font-bold">{t(lang, 'helpStepsTitle')}</h3>
            <ol className="list-decimal ms-5 mt-1 grid gap-1">
              {steps.map(k => <li key={k}>{t(lang, k)}</li>)}
            </ol>
          </div>
          <div>
            <h3 className="font-bold">{t(lang, 'helpExampleTitle')}</h3>
            <p className="mt-1">{t(lang, 'helpExample')}</p>
          </div>
          <div>
            <h3 className="font-bold">{t(lang, 'helpBackgroundTitle')}</h3>
            <p className="mt-1">{t(lang, 'helpBackground')}</p>
          </div>
          <p>{t(lang, 'helpApi')}</p>
          <p className="text-xs text-slate-400">{t(lang, 'helpLangNote')}</p>
        </div>
      </details>
    </section>
  );
}
