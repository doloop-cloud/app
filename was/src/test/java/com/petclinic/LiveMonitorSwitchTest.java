package com.petclinic;

import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LiveMonitorSwitchTest {
 private static class RecordingCoordinator extends MonitorCoordinator {
  boolean invoked;
  RecordingCoordinator() { super(null); }
  @Override public boolean runIfDue(Supplier<String> work) { invoked = true; return true; }
 }

 @Test void disabledMonitorDoesNotRun() {
  var coordinator = new RecordingCoordinator();
  new LiveMonitor(null, null, null, coordinator, false).poll();
  assertFalse(coordinator.invoked);
 }

 @Test void enabledMonitorUsesCoordinator() {
  var coordinator = new RecordingCoordinator();
  new LiveMonitor(null, null, null, coordinator, true).poll();
  assertTrue(coordinator.invoked);
 }
}
