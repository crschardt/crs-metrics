package crs.metrics.monitor;

import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.hardware.CentralProcessor.TickType;
import oshi.software.os.OperatingSystem;
import oshi.util.FormatUtil;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.util.List;
import java.util.logging.Logger;

public class SystemMonitor {
    private static final Logger logger = Logger.getLogger(SystemMonitor.class.getName());
    private final OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
    private final SystemInfo systemInfo;
    private final CentralProcessor cpu;
    private final OperatingSystem os;
    private HardwareAbstractionLayer hal;
    private long[] oldTicks; 
    private long lastTime = 0;
    private List<NetworkIF> iFaces;

    public SystemMonitor() {
        logger.fine("Starting SystemMonitor");
        systemInfo = new SystemInfo();
        hal = systemInfo.getHardware();
        os = systemInfo.getOperatingSystem();
        cpu = systemInfo.getHardware().getProcessor();
        oldTicks = new long[TickType.values().length];
        lastTime = System.currentTimeMillis();
        iFaces = hal.getNetworkIFs();
    }

    public void systemProperties() {
        var cs = hal.getComputerSystem();
        logger.info("System: " + cs.toString());
        logger.info("  Firmware: " + cs.getFirmware().toString());
        logger.info("  Baseboard: " + cs.getBaseboard().toString());
        logger.info(String.valueOf(os));
        logger.info("Uptime: " + FormatUtil.formatElapsedSecs(os.getSystemUptime()));
    }

    public void systemMemory() {
        var memory = hal.getMemory();
        logger.info("Physical Memory: " + memory.toString());
        var total = memory.getTotal();
        var used = total - memory.getAvailable();
        logger.info("  Used: " + FormatUtil.formatBytes(used));
        logger.info("  Total: " + FormatUtil.formatBytes(total));
        logger.info(String.format("  Percent: %.2f%%", (float)used/total * 100));
    }

    public void networkInterfaces() {
        for (var iFace : iFaces) {
            logger.info("Interface: " + iFace.getIndex() + "\n  " + iFace.toString());
        }

    }

    public void usbDevices() {
        for (var dev : hal.getUsbDevices(false)) {
            logger.info(dev.toString() + " [" + dev.getUniqueDeviceId() +"]" );
        }
    }

    public void checkCpuUsageOnce() {
        var cpuLoad = cpu.getSystemCpuLoad(1000) * 100;
        var currFreqs = cpu.getCurrentFreq();
        var maxFreq = cpu.getMaxFreq();
        logger.info(String.format("CPU Usage: %.2f%%", cpuLoad));
        for (var currFreq : currFreqs) {
            logger.info(String.format("Frequency: %s/%s (%.2f%%)", FormatUtil.formatHertz(currFreq), FormatUtil.formatHertz(maxFreq), 100.0*currFreq/maxFreq));
        }
    }

    public void checkCpuUsage() {
        var newTicks = cpu.getSystemCpuLoadTicks();
        var cpuLoad = cpu.getSystemCpuLoadBetweenTicks(oldTicks, newTicks) * 100;
        oldTicks = newTicks;
        logger.info(String.format("CPU Usage: %.2f%%, %.2f%% (osBean)", cpuLoad, 100.0*osBean.getSystemLoadAverage()/osBean.getAvailableProcessors()));
    }

    public void checkIpUsage() {
        var ip = os.getInternetProtocolStats();
        logger.info("TCPv4: " + ip.getTCPv4Stats());
        logger.info("UDPv4: " + ip.getUDPv4Stats());
    }

    public void checkNetworkIFs() {
        var now = System.currentTimeMillis();
        var dTime = (now - lastTime)/1000.0;
        for (var iFace: iFaces) {
            var lastBytesSent = iFace.getBytesSent();
            var lastBytesRecv = iFace.getBytesRecv();
            iFace.updateAttributes();
            var outBytes = iFace.getBytesSent() - lastBytesSent;
            var inBytes = iFace.getBytesRecv() - lastBytesRecv;
            if (outBytes > 0 || inBytes > 0 ) {
            logger.info("Interface: "+ iFace.getName() + " in: " 
                        + FormatUtil.formatBytes( (long)(inBytes/dTime) )  + "/s, out: " 
                        + FormatUtil.formatBytes( (long)(outBytes/dTime)) + "/s");
            }
        }
        lastTime = now;
    }

    public void checkSensors() {
        logger.info("CPU Temperature: " + hal.getSensors().getCpuTemperature());
    }
}
