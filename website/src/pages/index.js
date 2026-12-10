import React from 'react';
import Layout from '@theme/Layout';
import Link from '@docusaurus/Link';
import useBaseUrl from '@docusaurus/useBaseUrl';
import CodeBlock from '@theme/CodeBlock';
import styles from './styles.module.css';
import GuideArt from '../components/GuideArt';

const sponsors = ['andrew-selvia', 'bikaras'];

const schema = `syntax = "proto3";

message Person {
  string name = 1;
  int32 id = 2;
  optional string email = 3;
}`;

const generated = `final case class Person(
  name: String = "",
  id: Int = 0,
  email: Option[String] = None,
  // ...
) extends scalapb.GeneratedMessage {
  // Serialization, lenses and more.
}`;

const usage = `val person = Person(name = "Ada", id = 1)

val updated = person.update(
  _.email := "ada@example.com"
)

val bytes = updated.toByteArray
val restored = Person.parseFrom(bytes)`;

export default function Home() {
  return (
    <Layout
      title="ScalaPB: Protocol Buffer Compiler for Scala"
      description="Generate Scala case classes from Protocol Buffers. Parse, serialize and update immutable messages with ScalaPB.">
      <main className={styles.home}>
        <div className="container">
          <header className={styles.intro}>
            <div className={styles.heroIdentity}>
              <img className={styles.heroLogo} src={useBaseUrl('/img/ScalaPB.png')}
                width="1221" height="421" alt="ScalaPB" />
              <h1>Protocol buffers.<br />Scala case classes.</h1>
            </div>
            <div>
              <p className={styles.lead}>
                ScalaPB turns your <code>.proto</code> files into Scala case
                classes, with parsers, serializers and lenses ready to use.
              </p>
              <div className={styles.actions}>
                <Link className="button button--primary" to="/docs/installation">
                  Get started
                </Link>
                <Link className={styles.secondaryAction} to="/docs/getting-started">
                  Follow the tutorial
                </Link>
              </div>
            </div>
          </header>

          <section aria-label="From a protocol buffer definition to Scala" className={styles.generation}>
            <div className={styles.codePanel}>
              <CodeBlock language="protobuf" title="person.proto">{schema}</CodeBlock>
            </div>
            <div className={styles.generationArrow} aria-hidden="true">
              <svg viewBox="0 0 48 48" fill="none" focusable="false">
                <path d="M8 24h30M27 13l11 11-11 11" />
              </svg>
            </div>
            <div className={styles.codePanel}>
              <CodeBlock language="scala" title="Person.scala (simplified)">{generated}</CodeBlock>
            </div>
            <p className={styles.exampleNote}>
              Define your messages once. Generate Scala sources as part of your build.
              {' '}<Link to="/docs/generated-code">Explore the generated API.</Link>
            </p>
          </section>

          <section className={styles.usage} aria-labelledby="use-your-messages">
            <div className={styles.usageIntro}>
              <h2 id="use-your-messages">Immutable messages.<br />Familiar Scala.</h2>
              <p>
                Create messages with named arguments, update them with lenses,
                and read or write the standard protobuf binary format.
              </p>
              <p>
                Generated Scala and Java classes can live side by side, so you
                can adopt ScalaPB gradually.
              </p>
              <Link to="/docs/generated-code#updating-messages">Working with messages</Link>
            </div>
            <CodeBlock language="scala" title="Create, update and serialize">{usage}</CodeBlock>
          </section>

          <section className={styles.guides} aria-labelledby="build-with-scalapb">
            <h2 id="build-with-scalapb">Build with ScalaPB</h2>
            <div className={styles.guideGrid}>
              <div>
                <GuideArt kind="grpc" />
                <h3><Link to="/docs/grpc">Connect services with gRPC</Link></h3>
                <p>
                  Generate clients and servers. Use Scala futures or integrations
                  with ZIO, Cats Effect, Akka and Pekko.
                </p>
              </div>
              <div>
                <GuideArt kind="types" />
                <h3><Link to="/docs/custom-types">Use your own types</Link></h3>
                <p>
                  Map fields to domain types, choose collections, and share
                  customizations across your proto files.
                </p>
              </div>
              <div>
                <GuideArt kind="platforms" />
                <h3><Link to="/docs/generated-code">Share messages across platforms</Link></h3>
                <p>
                  Reuse your message definitions and Scala code across JVM, Scala.js
                  and Scala Native, with case classes, lenses and binary serialization.
                </p>
              </div>
            </div>
            <p className={styles.moreGuides}>
              Also working with <Link to="/docs/json">JSON</Link>,
              {' '}<Link to="/docs/sparksql">Spark</Link>, or
              {' '}<Link to="/docs/third-party-protos">third-party protos</Link>?
              There are guides for those too.
            </p>
          </section>

          <aside className={styles.support} aria-labelledby="sponsors">
            <div>
              <h2 id="sponsors">Sponsors</h2>
              <p>Thank you to our sponsors for supporting ScalaPB:</p>
              <ul className={styles.sponsorList}>
                {sponsors.map((username) => (
                  <li key={username}>
                    <Link href={`https://github.com/${username}`}>{username}</Link>
                  </li>
                ))}
              </ul>
            </div>
            <Link href="https://github.com/sponsors/thesamet">Sponsor ScalaPB</Link>
          </aside>
        </div>
      </main>
    </Layout>
  );
}
