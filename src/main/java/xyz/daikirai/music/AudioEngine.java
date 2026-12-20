package xyz.daikirai.music;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.DataLine.Info;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.Obuffer;
import javazoom.jl.decoder.SampleBuffer;

public final class AudioEngine {
   private static final int LINE_BUFFER_FRAMES = 8192;
   private final Object lock = new Object();
   private volatile boolean disposed;
   private volatile File file;
   private volatile boolean wantPlay;
   private volatile long seekRequestMs = -1L;
   private volatile float volume = 0.8F;
   private volatile float gain;
   private volatile long positionMs;
   private volatile long durationMs;
   private volatile float level;
   private volatile float peak;
   private volatile String error;
   private volatile boolean buffering;
   private volatile AudioEngine.Listener listener;
   private Thread thread;
   private volatile SourceDataLine line;
   private volatile long trackSerial;
   private volatile long endedSerial = -1L;

   public void setListener(AudioEngine.Listener value) {
      this.listener = value;
   }

   public void setVolume(float value) {
      this.volume = clamp(value, 0.0F, 1.0F);
   }

   public float volume() {
      return this.volume;
   }

   public void setDurationMs(long value) {
      this.durationMs = Math.max(0L, value);
   }

   public long durationMs() {
      return this.durationMs;
   }

   public long positionMs() {
      return this.positionMs;
   }

   public float level() {
      return this.level;
   }

   public float peak() {
      return this.peak;
   }

   public boolean isBuffering() {
      return this.buffering;
   }

   public String error() {
      return this.error;
   }

   public boolean isPlaying() {
      return this.wantPlay && this.file != null;
   }

   public boolean hasTrack() {
      return this.file != null;
   }

   public void play(File target, long startAtMs) {
      if (target != null && target.isFile()) {
         synchronized (this.lock) {
            this.file = target;
            this.seekRequestMs = startAtMs > 0L ? startAtMs : -1L;
            this.positionMs = Math.max(0L, startAtMs);
            this.error = null;
            this.buffering = true;
            this.wantPlay = true;
            this.gain = 0.0F;
            this.endedSerial = -1L;
            this.trackSerial++;
            this.ensureThread();
            this.lock.notifyAll();
         }
      } else {
         this.error = "missing audio file";
      }
   }

   public void pause() {
      this.wantPlay = false;
   }

   public void resume() {
      if (this.file != null) {
         if (this.endedSerial == this.trackSerial) {
            this.seekRequestMs = 0L;
            this.positionMs = 0L;
         }

         this.wantPlay = true;
      }
   }

   public void stop() {
      synchronized (this.lock) {
         this.wantPlay = false;
         this.file = null;
         this.buffering = false;
         this.positionMs = 0L;
         this.level = 0.0F;
         this.peak = 0.0F;
         this.endedSerial = -1L;
         this.trackSerial++;
         this.lock.notifyAll();
      }
   }

   public void seek(long ms) {
      long target = Math.max(0L, ms);
      this.seekRequestMs = target;
      this.positionMs = target;
   }

   public void dispose() {
      this.disposed = true;
      this.stop();
      Thread worker = this.thread;
      if (worker != null) {
         worker.interrupt();
      }
   }

   private void ensureThread() {
      if (this.thread == null || !this.thread.isAlive()) {
         Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
               AudioEngine.this.loop();
            }
         }, "neoraven-music");
         worker.setDaemon(true);
         worker.setPriority(6);
         this.thread = worker;
         worker.start();
      }
   }

   private void loop() {
      while (!this.disposed) {
         File target;
         long serial;
         synchronized (this.lock) {
            while (!this.disposed && this.file == null) {
               try {
                  this.lock.wait(200L);
               } catch (InterruptedException e) {
                  if (this.disposed) {
                     return;
                  }
               }
            }

            target = this.file;
            serial = this.trackSerial;
         }

         if (!this.disposed && target != null) {
            if (serial == this.endedSerial && this.seekRequestMs < 0L) {
               sleep(120L);
            } else {
               try {
                  this.runTrack(target, serial);
               } catch (Throwable t) {
                  this.error = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
                  this.buffering = false;
                  this.wantPlay = false;
                  this.closeLine();
                  sleep(160L);
               }
            }
         }
      }

      this.closeLine();
   }

   private void runTrack(File target, long serial) throws Exception {
      this.buffering = true;
      this.error = null;
      this.level = 0.0F;
      this.peak = 0.0F;
      Bitstream stream = null;
      SourceDataLine output = null;

      try {
         stream = new Bitstream(new BufferedInputStream(new FileInputStream(target), 262144));
         Header header = stream.readFrame();
         if (header == null) {
            throw new IOException("no mp3 frame");
         }

         Decoder decoder = new Decoder();
         SampleBuffer buffer = decode(decoder, header, stream);
         int frequency = decoder.getOutputFrequency() > 0 ? decoder.getOutputFrequency() : 44100;
         int channels = Math.max(1, Math.min(2, decoder.getOutputChannels()));
         long baseMs = 0L;
         long seek = this.seekRequestMs;
         this.seekRequestMs = -1L;
         if (seek > 0L) {
            long[] aligned = new long[1];
            Header targetHeader = skipTo(stream, frequency, seek, aligned);
            baseMs = aligned[0];
            if (targetHeader == null) {
               return;
            }

            buffer = decode(decoder, targetHeader, stream);
            if (buffer == null) {
               return;
            }
         }

         AudioFormat format = new AudioFormat(frequency, 16, channels, true, false);
         Info info = new Info(SourceDataLine.class, format);
         output = (SourceDataLine)AudioSystem.getLine(info);
         output.open(format, 8192 * channels * 2);
         output.start();
         this.line = output;
         this.buffering = false;
         this.positionMs = baseMs;
         long playedFrames = 0L;
         byte[] pcm = new byte[4608];
         float gainStep = 256.0F / Math.max(1, frequency);

         while (!this.disposed) {
            if (serial != this.trackSerial) {
               return;
            }

            long pendingSeek = this.seekRequestMs;
            if (pendingSeek >= 0L) {
               this.seekRequestMs = -1L;
               output.flush();
               Bitstream fresh = new Bitstream(new BufferedInputStream(new FileInputStream(target), 262144));
               Header freshHeader = fresh.readFrame();
               if (freshHeader == null) {
                  fresh.close();
                  return;
               }

               decoder = new Decoder();
               buffer = decode(decoder, freshHeader, fresh);
               if (buffer == null) {
                  fresh.close();
                  return;
               }

               int freshChannels = Math.max(1, Math.min(2, decoder.getOutputChannels()));
               if (freshChannels != channels) {
                  fresh.close();
                  return;
               }

               closeQuietly(stream);
               stream = fresh;
               long[] aligned = new long[1];
               Header targetHeader = skipTo(stream, frequency, pendingSeek, aligned);
               baseMs = aligned[0];
               playedFrames = 0L;
               this.positionMs = baseMs;
               this.gain = 0.0F;
               if (targetHeader == null) {
                  return;
               }

               buffer = decode(decoder, targetHeader, stream);
               if (buffer == null) {
                  return;
               }
            } else if (!this.wantPlay) {
               sleep(25L);
               this.level *= 0.7F;
               this.peak *= 0.7F;
            } else {
               float targetGain = this.volume;
               this.gain = this.gain < targetGain ? Math.min(targetGain, this.gain + gainStep) : Math.max(targetGain, this.gain - gainStep);
               int interleaved = buffer.getBufferLength();
               int frames = Math.max(0, interleaved / Math.max(1, channels));
               int bytes = toPcm16(buffer.getBuffer(), interleaved, channels, this.gain, pcm);
               if (bytes > 0) {
                  output.write(pcm, 0, bytes);
               }

               playedFrames += frames;
               this.positionMs = baseMs + playedFrames * 1000L / frequency;
               this.updateLevel(buffer.getBuffer(), interleaved, channels);
               Header next = stream.readFrame();
               if (next == null) {
                  break;
               }

               buffer = decode(decoder, next, stream);
               if (buffer == null) {
                  break;
               }
            }
         }

         output.drain();
      } finally {
         closeQuietly(stream);
         if (this.line == output) {
            this.line = null;
         }

         close(output);
      }

      boolean ended = !this.disposed && serial == this.trackSerial && this.wantPlay;
      if (ended) {
         this.positionMs = this.durationMs > 0L ? this.durationMs : this.positionMs;
         this.buffering = false;
         this.wantPlay = false;
         this.endedSerial = serial;
         AudioEngine.Listener callback = this.listener;
         if (callback != null) {
            try {
               callback.onTrackEnded();
            } catch (Throwable var31) {
            }
         }
      }
   }

   private static SampleBuffer decode(Decoder decoder, Header header, Bitstream stream) throws Exception {
      if (header == null) {
         return null;
      }

      Obuffer decoded = decoder.decodeFrame(header, stream);
      stream.closeFrame();
      return decoded instanceof SampleBuffer ? (SampleBuffer)decoded : null;
   }

   private static Header skipTo(Bitstream stream, int frequency, long targetMs, long[] aligned) throws Exception {
      long frames = 0L;

      for (Header header = stream.readFrame(); header != null; header = stream.readFrame()) {
         long position = frames * 1000L / Math.max(1, frequency);
         if (position >= targetMs) {
            aligned[0] = position;
            return header;
         }

         frames += header.version() == 1 ? 1152L : 576L;
         stream.closeFrame();
      }

      aligned[0] = frames * 1000L / Math.max(1, frequency);
      return null;
   }

   private static int toPcm16(short[] source, int interleaved, int channels, float gain, byte[] out) {
      int count = interleaved;
      if (count > source.length) {
         count = source.length;
      }

      if (count * 2 > out.length) {
         count = out.length / 2;
      }

      for (int i = 0; i < count; i++) {
         int value = (int)(source[i] * gain);
         if (value > 32767) {
            value = 32767;
         } else if (value < -32768) {
            value = -32768;
         }

         out[i * 2] = (byte)(value & 0xFF);
         out[i * 2 + 1] = (byte)(value >> 8 & 0xFF);
      }

      return count * 2;
   }

   private void updateLevel(short[] source, int interleaved, int channels) {
      int count = Math.min(interleaved, source.length);
      if (count > 0) {
         double sum = 0.0;
         int peakValue = 0;

         for (int i = 0; i < count; i++) {
            int value = source[i];
            sum += (double)value * value;
            int absolute = value < 0 ? -value : value;
            if (absolute > peakValue) {
               peakValue = absolute;
            }
         }

         float rms = (float)Math.sqrt(sum / count) / 32768.0F;
         this.level = this.level + (rms - this.level) * 0.35F;
         this.peak = Math.max(peakValue / 32768.0F, this.peak * 0.82F);
      }
   }

   private void closeLine() {
      SourceDataLine current = this.line;
      this.line = null;
      close(current);
   }

   private static void close(SourceDataLine output) {
      if (output != null) {
         try {
            output.stop();
            output.flush();
            output.close();
         } catch (Throwable var2) {
         }
      }
   }

   private static void closeQuietly(Bitstream stream) {
      if (stream != null) {
         try {
            stream.close();
         } catch (Throwable var2) {
         }
      }
   }

   private static void sleep(long ms) {
      try {
         Thread.sleep(ms);
      } catch (InterruptedException var3) {
      }
   }

   private static float clamp(float value, float min, float max) {
      return value < min ? min : (value > max ? max : value);
   }

   public interface Listener {
      void onTrackEnded();
   }
}
