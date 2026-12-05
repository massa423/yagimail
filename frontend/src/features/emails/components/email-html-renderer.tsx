'use client';

import { useRef, useEffect, useState, useCallback } from 'react';

type EmailHtmlRendererProps = {
  html: string;
};

const EXTERNAL_LINK_PROTOCOLS = new Set(['http:', 'https:', 'mailto:', 'tel:']);

// The sandbox blocks navigating the app's window, and a link opening inside
// the frame shows the page cramped (or not at all, for sites that refuse to
// be framed), so every external link opens in a new tab.
function openLinksInNewTab(doc: Document) {
  doc
    .querySelectorAll<
      HTMLAnchorElement | HTMLAreaElement
    >('a[href], area[href]')
    .forEach((link) => {
      if (link.getAttribute('href')?.startsWith('#')) {
        link.target = '_self';
      } else if (EXTERNAL_LINK_PROTOCOLS.has(link.protocol)) {
        link.target = '_blank';
        link.rel = 'noopener noreferrer';
      } else {
        link.removeAttribute('href');
      }
    });
}

export function EmailHtmlRenderer({ html }: EmailHtmlRendererProps) {
  const iframeRef = useRef<HTMLIFrameElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const [height, setHeight] = useState(300);
  const [scale, setScale] = useState(1);

  // No CSS overrides - render email HTML as-is, then scale to fit.
  // The frame shares the app's origin and popups escape the sandbox, so the
  // CSP keeps javascript: links from running script in a popup; it applies
  // from the start, before openLinksInNewTab runs on load. <base> opens links
  // in a new tab until then.
  const srcdoc = `
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="script-src 'none'">
<base target="_blank">
<style>
  html, body {
    margin: 0;
    padding: 0;
  }
</style>
</head>
<body>${html}</body>
</html>`;

  const adjustSize = useCallback(() => {
    const iframe = iframeRef.current;
    const container = containerRef.current;
    if (!iframe || !container) return;

    try {
      const doc = iframe.contentDocument;
      if (!doc?.body) return;

      // Get the natural content width (scrollWidth captures overflow)
      const contentWidth = Math.max(
        doc.body.scrollWidth,
        doc.documentElement.scrollWidth,
      );
      const containerWidth = container.clientWidth;

      // Calculate scale factor if content overflows
      const newScale =
        contentWidth > containerWidth ? containerWidth / contentWidth : 1;
      setScale(newScale);

      // Get content height and adjust for scale
      const contentHeight = Math.max(
        doc.body.scrollHeight,
        doc.documentElement.scrollHeight,
      );
      setHeight(contentHeight * newScale);
    } catch {
      // cross-origin restriction — ignore
    }
  }, []);

  useEffect(() => {
    const iframe = iframeRef.current;
    if (!iframe) return;

    const handleLoad = () => {
      if (iframe.contentDocument) {
        openLinksInNewTab(iframe.contentDocument);
      }
      adjustSize();
    };

    iframe.addEventListener('load', handleLoad);
    return () => iframe.removeEventListener('load', handleLoad);
  }, [html, adjustSize]);

  return (
    <div ref={containerRef} style={{ width: '100%', overflow: 'hidden' }}>
      <iframe
        ref={iframeRef}
        srcDoc={srcdoc}
        sandbox="allow-same-origin allow-popups allow-popups-to-escape-sandbox"
        style={{
          width: scale < 1 ? `${100 / scale}%` : '100%',
          height: scale < 1 ? `${height / scale}px` : `${height}px`,
          border: 'none',
          display: 'block',
          transform: scale < 1 ? `scale(${scale})` : undefined,
          transformOrigin: 'top left',
        }}
        title="メール本文"
      />
    </div>
  );
}
