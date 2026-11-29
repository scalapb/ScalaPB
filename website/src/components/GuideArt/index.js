import React from 'react';
import styles from '../../pages/styles.module.css';

// Decorative diagrams; the adjacent headings and descriptions carry the meaning.
export default function GuideArt({kind}) {
  return (
    <svg className={styles.guideArt} viewBox="0 0 240 128" fill="none"
      aria-hidden="true" focusable="false">
      <ellipse className={styles.artWash} cx="120" cy="67" rx="98" ry="51" />
      <g stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        {kind === 'grpc' && <>
          <path d="M75 48h90m-9-7 9 7-9 7M165 80H75m9-7-9 7 9 7" />
          <rect className={styles.artSurface} x="24" y="29" width="51" height="70" rx="7" />
          <rect className={styles.artSurface} x="165" y="29" width="51" height="70" rx="7" />
          <path d="M36 45h27M36 58h17M177 45h27M177 58h17" />
          <circle cx="49" cy="84" r="4" /><circle cx="190" cy="84" r="4" />
          <rect className={styles.artSurface} x="109" y="40" width="18" height="16" rx="3" />
          <rect className={styles.artSurface} x="113" y="72" width="18" height="16" rx="3" />
        </>}
        {kind === 'types' && <>
          <rect className={styles.artSurface} x="16" y="43" width="84" height="44" rx="6" />
          <rect className={styles.artSurface} x="140" y="43" width="84" height="44" rx="6" />
          <path d="M106 65h28m-7-6 7 6-7 6" />
          <g fill="currentColor" stroke="none" textAnchor="middle"
            fontFamily="var(--ifm-font-family-monospace)" fontSize="14">
            <text x="58" y="70">string</text>
            <text x="182" y="70">Email</text>
          </g>
        </>}
        {kind === 'platforms' && <>
          <rect className={styles.artSurface} x="18" y="4" width="204" height="53" rx="5" />
          <path d="M18 25h204" />
          <g fill="currentColor" stroke="none">
            <text x="30" y="19" fontFamily="var(--ifm-font-family-base)"
              fontSize="11" fontWeight="600">Shared Scala code</text>
            <text x="120" y="44" textAnchor="middle"
              fontFamily="var(--ifm-font-family-monospace)" fontSize="13">
              {'Person(name = "Ada")'}
            </text>
          </g>
          <path d="M120 57v29M40 86V71h160v15m-165-5 5 5 5-5m70 0 5 5 5-5m70 0 5 5 5-5" />
          {[{x: 4, label: 'JVM'}, {x: 84, label: 'Scala.js'}, {x: 164, label: 'Scala Native'}].map(({x, label}) => (
            <g key={label}>
              <rect className={styles.artSurface} x={x} y="91" width="72" height="30" rx="5" />
              <text x={x + 36} y="110" fill="currentColor" stroke="none" textAnchor="middle"
                fontFamily="var(--ifm-font-family-base)" fontSize="11" fontWeight="600">
                {label}
              </text>
            </g>
          ))}
        </>}
      </g>
    </svg>
  );
}
