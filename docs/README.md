## Development environment for writing docs

Use JDK 17 or newer, sbt, Node.js 20 or newer, and Yarn 1. The repository's
`nix-shell` provides these tools.

From the repository root, start sbt and type:

    docs/mdoc --watch

In another terminal, navigate to the `website` directory:

    yarn install --frozen-lockfile
    yarn start

Edit the documents under `docs/src/main/markdown`. mdoc checks Scala examples
marked with `mdoc` and writes the rendered Markdown to `docs/target/mdoc`.
The docs are served locally at http://localhost:3000/.

Before submitting documentation changes, run from the repository root:

    sbt "docs/clean; docs/mdoc"
    cd website
    yarn install --frozen-lockfile
    yarn build

Cleaning the docs output removes pages left behind by renames or deletions.
Docusaurus checks links in the rendered site. Keep links to moved sections
working, and use `scala mdoc` blocks for complete Scala examples when possible.
Generated API sketches with omitted methods should remain ordinary code blocks.

See [the website README](../website/README.md) for deployment instructions.
