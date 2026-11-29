import com.thesamet.proto.e2e.service.SealedResponseMessage
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.must.Matchers
import scalapb.grpc.ProtoInputStream
import com.thesamet.proto.e2e.service.Res1

import java.io.{ByteArrayOutputStream, IOException, OutputStream}
import scala.util.Random

class ProtoInputStreamSpec extends AnyFunSpec with Matchers {

  trait Setup {
    // message.serializedSize == 4
    val message = SealedResponseMessage(
      SealedResponseMessage.SealedValue.Res1(Res1(42))
    )
    val stream    = new ProtoInputStream(message)
    def newBuffer = Array.fill[Byte](message.serializedSize * 2)(0)

    def fullyDrainStream() = {
      stream.read(newBuffer, 0, message.serializedSize + 1)
    }

    def partiallyDrainStream() = {
      stream.read(newBuffer, 0, message.serializedSize - 1)
    }
  }

  describe("#drainTo()") {
    def assertDrained(stream: ProtoInputStream[?]): org.scalatest.Assertion = {
      stream.available() must be(0)
      stream.read() must be(-1)
      stream.read(new Array[Byte](1), 0, 1) must be(-1)
      an[IllegalStateException] should be thrownBy stream.message
      val target = new ByteArrayOutputStream
      stream.drainTo(target) must be(0)
      target.size() must be(0)
    }

    it("writes the full message once and exhausts the stream") {
      new Setup {
        val target = new ByteArrayOutputStream
        stream.drainTo(target) must be(message.serializedSize)
        target.toByteArray must be(message.toByteArray)
        assertDrained(stream)
      }
    }

    it("drains an empty message") {
      val stream = new ProtoInputStream(SealedResponseMessage.defaultInstance)
      val target = new ByteArrayOutputStream
      stream.drainTo(target) must be(0)
      target.size() must be(0)
      assertDrained(stream)
    }

    for (readCount <- 1 to 4) {
      it(s"writes only the remaining bytes after $readCount single-byte reads") {
        new Setup {
          val bytes = message.toByteArray
          for (index <- 0 until readCount) {
            stream.read() must be(bytes(index) & 0xff)
          }
          val target = new ByteArrayOutputStream
          stream.drainTo(target) must be(bytes.length - readCount)
          target.toByteArray must be(bytes.drop(readCount))
          assertDrained(stream)
        }
      }
    }

    it("writes only the remaining bytes after a partial buffered read") {
      new Setup {
        partiallyDrainStream()
        val target = new ByteArrayOutputStream
        stream.drainTo(target) must be(1)
        target.toByteArray must be(message.toByteArray.takeRight(1))
        assertDrained(stream)
      }
    }

    it("writes nothing after a full buffered read") {
      new Setup {
        fullyDrainStream()
        val target = new ByteArrayOutputStream
        stream.drainTo(target) must be(0)
        target.size() must be(0)
        assertDrained(stream)
      }
    }

    for (partiallyRead <- Seq(false, true)) {
      it(
        s"propagates output failures without marking the stream drained (partiallyRead=$partiallyRead)"
      ) {
        new Setup {
          if (partiallyRead) partiallyDrainStream()
          val remaining = stream.available()
          val failure   = new IOException("output failed")
          val target    = new OutputStream {
            override def write(value: Int): Unit = throw failure
          }
          val thrown = intercept[IOException](stream.drainTo(target))
          thrown must be theSameInstanceAs (failure)
          stream.available() must be(remaining)
          val retry = new ByteArrayOutputStream
          stream.drainTo(retry) must be(remaining)
          retry.toByteArray must be(message.toByteArray.takeRight(remaining))
          assertDrained(stream)
        }
      }
    }
  }

  describe("#available()") {
    it("returns full length for a fresh stream") {
      new Setup {
        stream.available() must be(message.serializedSize)
      }
    }

    it("returns zero for drained stream") {
      new Setup {
        fullyDrainStream()

        stream.available() must be(0)
      }
    }

    it("returns remaining length for partially drained stream") {
      new Setup {
        partiallyDrainStream()

        stream.available() must be(1)
      }
    }
  }

  describe("#read(buffer, offset, length)") {

    it("returns -1 for a fully drained stream") {
      new Setup {
        fullyDrainStream()

        stream.read(newBuffer, 0, 10) must be(-1)
      }
    }

    it("returns requested length and fills the buffer") {
      new Setup {
        val buf1 = newBuffer
        stream.read(buf1, 0, 2) must be(2)
        buf1.take(2) must be(message.toByteArray.take(2))
      }
    }

    it("fully readable in chunks") {
      new Setup {
        var offset = 0
        var count  = 0
        var buf    = newBuffer
        val res    = Array.newBuilder[Byte]
        while ({
          res ++= buf.slice(offset, offset + count)
          buf = newBuffer
          offset += count
          count = stream.read(buf, offset, Random.nextInt(3))
          count !== -1
        }) {}

        res.result() must be(message.toByteArray)
      }
    }
  }

  describe("#read()") {

    it("returns bytes for a fresh stream") {
      new Setup {
        val bytes = message.toByteArray

        stream.read() must be(bytes(0))
        stream.read() must be(bytes(1))
        stream.read() must be(bytes(2))
      }
    }

    it("returns -1 when fully drained") {
      new Setup {
        fullyDrainStream()

        stream.read() must be(-1)
      }
    }

    it("returns next byte when partially drained") {
      new Setup {
        partiallyDrainStream()

        stream.read() must be(message.toByteArray.last)
      }
    }
  }

  describe("#message") {
    it("returns the same instance passed in the constructor") {
      new Setup {
        stream.message must be theSameInstanceAs (message)
      }
    }

    it("throws when fully drained") {
      new Setup {
        fullyDrainStream()

        an[IllegalStateException] should be thrownBy stream.message
      }
    }

    it("throws when partially drained") {
      new Setup {
        partiallyDrainStream()

        an[IllegalStateException] should be thrownBy stream.message
      }
    }
  }
}
