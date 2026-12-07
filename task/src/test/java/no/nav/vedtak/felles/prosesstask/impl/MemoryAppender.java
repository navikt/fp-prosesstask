package no.nav.vedtak.felles.prosesstask.impl;

import java.util.List;

import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

public class MemoryAppender extends ListAppender<ILoggingEvent> {
    public MemoryAppender(String name) {
        this.name = name;
    }

    public void reset() {
        this.list.clear();
    }

    public List<ILoggingEvent> search(String string, Level level) {
        return this.list.stream()
                .filter(event -> event.getMessage().contains(string)
                        && event.getLevel().equals(level))
                .toList();
    }

    public static MemoryAppender sniff(Class<?> clazz) {
        return sniff(LoggerFactory.getLogger(clazz));
    }

    public static MemoryAppender sniff(org.slf4j.Logger logger) {
        var log = (Logger) logger;
        log.setLevel(Level.INFO);
        var sniffer = new MemoryAppender(log.getName());
        log.addAppender(sniffer);
        sniffer.start();
        return sniffer;
    }

}
