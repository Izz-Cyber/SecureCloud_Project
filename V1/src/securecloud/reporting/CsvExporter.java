package securecloud.reporting;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Locale;

/**
 * Exports simulation results to CSV files:
 *   1. securecloud_results.csv — Mandatory deliverable with exact required columns:
 *      CloudletId,VMId,HostId,StartTime,FinishTime,ExecutionTime,Cost,Status
 *   2. scenario_comparison.csv — All 6 performance & cost scenarios side-by-side
 *   3. vm_config_cost_analysis.csv — Cost & performance breakdown per VM Configuration
 */
public class CsvExporter {

    private static void ensureParentDir(String filePath) {
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }

    /**
     * Exports the mandatory Cloudlet-level results CSV with the exact required columns.
     */
    public static void exportCloudletResults(String filePath, List<SimulationMetrics.CloudletRecord> records)
            throws IOException {
        ensureParentDir(filePath);
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.println("CloudletId,VMId,HostId,StartTime,FinishTime,ExecutionTime,Cost,Status");
            for (SimulationMetrics.CloudletRecord r : records) {
                writer.printf(Locale.US, "%d,%d,%d,%.2f,%.2f,%.2f,%.4f,%s%n",
                        r.cloudletId,
                        r.vmId,
                        r.hostId,
                        r.startTime,
                        r.finishTime,
                        r.executionTime,
                        r.totalCost,
                        r.status);
            }
        }
    }

    /**
     * Exports the 6-scenario Performance Tuning & Cost comparison table.
     */
    public static void exportScenarioComparison(String filePath, List<SimulationMetrics> scenarios)
            throws IOException {
        ensureParentDir(filePath);
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.println("Scenario,VmAllocationPolicy,CloudletScheduler,ActiveHosts,AvgExecutionTime,TotalExecutionTime,AvgWaitingTime,Makespan,ActiveExecWindow,CpuUtilizationPercent,DatacenterCpuUtilPercent,CpuCost,MemoryCost,StorageCost,BandwidthCost,TotalCost,HostDistribution");
            for (SimulationMetrics m : scenarios) {
                writer.printf(Locale.US, "%s,%s,%s,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.4f,%.4f,%.4f,%.4f,%.4f,\"%s\"%n",
                        m.scenarioName,
                        m.vmPolicyName,
                        m.cloudletSchedulerName,
                        m.activeHosts,
                        m.avgExecutionTime,
                        m.totalExecutionTime,
                        m.avgWaitingTime,
                        m.makespan,
                        m.activeExecutionWindow,
                        m.cpuUtilizationPercent,
                        m.datacenterCpuUtilPercent,
                        m.totalCpuCost,
                        m.totalMemCost,
                        m.totalStorageCost,
                        m.totalBwCost,
                        m.totalCost,
                        m.hostDistribution);
            }
        }
    }

    /**
     * Exports the VM Configuration cost & performance analysis (Standard vs Secure-Pro vs High-Backup).
     */
    public static void exportVmTierAnalysis(String filePath, List<SimulationMetrics.VmTierSummary> tiers)
            throws IOException {
        ensureParentDir(filePath);
        try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
            writer.println("VmConfiguration,VmCount,CloudletCount,CpuCost,MemoryCost,StorageCost,BandwidthCost,TotalCost,AvgCostPerVm,AvgCostPerCloudlet,AvgExecutionTime");
            for (SimulationMetrics.VmTierSummary t : tiers) {
                writer.printf(Locale.US, "%s,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.2f%n",
                        t.tierName,
                        t.vmCount,
                        t.cloudletCount,
                        t.totalCpuCost,
                        t.totalMemCost,
                        t.totalStorageCost,
                        t.totalBwCost,
                        t.totalCost,
                        t.avgCostPerVm,
                        t.avgCostPerCloudlet,
                        t.avgExecTime);
            }
        }
    }
}
