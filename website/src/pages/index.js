import React from 'react';
import clsx from 'clsx';
import Layout from '@theme/Layout';
import Link from '@docusaurus/Link';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import useBaseUrl from '@docusaurus/useBaseUrl';
import styles from './styles.module.css';

const features = [
  {
    title: <>Easy to Use</>,
    description: (
      <>
        ScalaPB translates Protocol Buffers to Scala case classes.
        The generated API is easy to use!
      </>
    ),
  },
  {
    title: <>Supports proto2 and proto3</>,
    description: (
      <>
        ScalaPB is built as a protoc plugin and generates Scala code
        from your protocol buffer definitions.
      </>
    ),
  },
  {
    title: <>Nested updates</>,
    description: (
      <>
        Updating immutable nested structures is easy with optional
        lenses support. <a href="docs/generated-code#updating-messages">Learn more.</a>
      </>
    ),
  },
  {
    title: <>Interoperate with Java</>,
    description: (
      <>
        Scala Protocol Buffers can be converted to Java and vice versa. Scala and
        Java protobufs can co-exist in the same project to make it easier to gradually
        migrate, or interact with legacy Java APIs.
      </>
    ),
  },
  {
    title: <>Scala.js support</>,
    description: (
      <>
        ScalaPB fully supports Scala.js so you can write Scala programs that use your
        domain-specific Protocol Buffers in the browser! <a href="docs/scala.js">Learn more.</a>
      </>
    ),
  },
  {
    title: <>gRPC</>,
    description: (
      <>
        Build gRPC servers and clients with ScalaPB. ScalaPB ships with its
        own wrapper around the official gRPC Java implementation. There are gRPC
        libraries for ZIO, Cats Effect and Akka. <a href="docs/grpc">Learn more.</a>
      </>
    ),
  },
];

const sponsors = [];

function Feature({imageUrl, title, description}) {
  const imgUrl = useBaseUrl(imageUrl);
  return (
    <div className={clsx('col col--4', styles.feature)}>
      {imgUrl && (
        <div className="text--center">
          <img className={styles.featureImage} src={imgUrl} alt={title} />
        </div>
      )}
      <h3>{title}</h3>
      <p>{description}</p>
    </div>
  );
}

function Sponsor({name, profileUrl}) {
  return (
    <div className={clsx('col col--4', styles.sponsor)}>
      <a href={profileUrl}>{name}</a>
    </div>
  );
}

function Home() {
  const context = useDocusaurusContext();
  const {siteConfig = {}} = context;
  const img = useBaseUrl('img/ScalaPB.png');
  return (
    <Layout
      title="ScalaPB: Protocol Buffer Compiler for Scala"
      description="ScalaPB compiles protocol buffers into Scala case classes.">
      <header className={clsx('hero hero--primary', styles.heroBanner)}>
        <div className="container">
          <img src={img} width="80%" alt="ScalaPB"/>
          <p className="hero__subtitle">{siteConfig.tagline}</p>
          <div className={styles.buttons}>
            <Link
              className={clsx(
                styles.indexCtasGetStartedButton,
              )}
              to={useBaseUrl('docs/')}>
              Get Started
            </Link>
          </div>
        </div>
        <svg className={styles.heroWave} viewBox="0 0 1440 100" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
          <path d="M0,30 C240,55 480,5 720,30 C960,55 1200,5 1440,30 L1440,65 C1200,40 960,90 720,65 C480,40 240,90 0,65 Z" fill="var(--hero-wave-fill)"/>
        </svg>
      </header>
      <main>
        {features && features.length > 0 && (
          <section className={styles.features}>
            <div className="container">
              <div className="row">
                {features.map((props, idx) => (
                  <Feature key={idx} {...props} />
                ))}
              </div>
            </div>
          </section>
        )}
        <section className={styles.sponsors}>
          <div className="container">
            <h3>Sponsors</h3>
              {sponsors.map((props, idx) => (
                <Sponsor key={idx} {...props} />
              ))}
            <a href="https://github.com/sponsors/thesamet">Become a sponsor to appear here!</a>
          </div>
        </section>
      </main>
    </Layout>
  );
}

export default Home;
