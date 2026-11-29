module.exports = {
  someSidebar: [
    {
      type: 'category',
      label: 'Getting Started',
      collapsed: false,
      items: ['intro', 'installation', 'getting-started', 'upgrading'],
    },
    {
      type: 'category',
      label: 'Generated API',
      items: ['generated-code', 'sealed-oneofs', 'editions'],
    },
    {
      type: 'category',
      label: 'Customization',
      items: ['customizations', 'custom-types', 'package-scoped-options', 'transformations', 'user_defined_options'],
    },
    {
      type: 'category',
      label: 'Builds and Integrations',
      items: ['sbt-settings', 'scalapbc', 'dotty', 'scala.js', 'third-party-protos', 'common-protos', 'grpc', 'json', 'sparksql', 'validation'],
    },
    {
      type: 'category',
      label: 'Advanced Development',
      items: ['generic', 'writing-plugins'],
    },
    {
      type: 'category',
      label: 'Troubleshooting and Help',
      items: ['faq', 'contact', 'legacy-upgrading'],
    },
  ],
};
