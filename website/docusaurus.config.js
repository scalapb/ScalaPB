const prismThemes = require('./prismThemes');

module.exports = {
  title: 'ScalaPB',
  markdown: {
    // Treat .md files as CommonMark so legacy {{...}} template vars in
    // mdoc-generated docs don't get parsed as JSX expressions by MDX 3.
    format: 'detect',
  },
  tagline: 'Protocol Buffer Compiler for Scala',
  url: 'https://scalapb.github.io/',
  baseUrl: '/',
  onBrokenLinks: 'throw',
  favicon: 'img/favicon.ico',
  organizationName: 'scalapb', // Usually your GitHub org/user name.
  projectName: 'scalapb.github.io',
  themeConfig: {
    colorMode: {respectPrefersColorScheme: true},
    docs: {sidebar: {hideable: true}},
    image: 'https://scalapb.github.io/img/scalapb-social-light.png',
    navbar: {
      logo: {
        alt: 'ScalaPB',
        src: 'img/ScalaPB.png',
      },
      items: [
        {
          to: 'docs/',
          activeBasePath: 'docs',
          label: 'Docs',
          position: 'left',
        },
        {
          href: 'https://scalapb.github.io/api/scalapb',
          label: 'API',
          position: 'left',
        },
        {
          href: 'https://github.com/scalapb/ScalaPB',
          label: 'GitHub',
          position: 'right',
        },
      ],
    },
    footer: {
      style: 'dark',
      links: [
        {
          title: 'Docs',
          items: [
            {
              label: 'Introduction',
              to: 'docs/',
            },
            {
              label: 'Installation',
              to: 'docs/installation',
            },
            {
              label: 'ScalaDoc',
              href: 'https://scalapb.github.io/api/scalapb'
            },
          ],
        },
        {
          title: 'Community',
          items: [
            {
              label: 'Stack Overflow',
              href: 'https://stackoverflow.com/questions/tagged/scalapb',
            },
            {
              label: 'Google Groups',
              href: 'https://groups.google.com/g/scalapb',
            },
          ],
        },
        {
          title: 'More',
          items: [
            {
              label: 'GitHub',
              href: 'https://github.com/scalapb/ScalaPB',
            },
          ],
        },
      ],
      copyright: `Copyright © 2014-${new Date().getFullYear()}, <a href="https://www.linkedin.com/in/nadav-samet/">Nadav Samet</a>`,
    },
    prism: {
      additionalLanguages: ['java', 'scala', 'protobuf'],
      theme: prismThemes.light,
      darkTheme: prismThemes.dark,
    },
  },
  presets: [
    [
      '@docusaurus/preset-classic',
      {
        docs: {
          sidebarPath: require.resolve('./sidebars.js'),
          // Read the documentation rendered by docs/mdoc.
          path: '../docs/target/mdoc',
          editUrl: ({docPath}) =>
            `https://github.com/scalapb/ScalaPB/edit/master/docs/src/main/markdown/${docPath}`,
        },
        blog: false,
        theme: {
          customCss: require.resolve('./src/css/custom.css'),
        },
      },
    ],
  ],
};
