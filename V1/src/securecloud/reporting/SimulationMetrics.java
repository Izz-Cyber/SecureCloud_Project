package securecloud.reporting;

import java.util.List;

/**
 * Holds aggregated performance, utilization, host placement, and cost metrics
 * for a single simulation scenario (VM Allocation Policy x Cloudlet Scheduler).
 */
public class SimulationMetrics {

    public static class CloudletRecord {
        public final int cloudletId;
        public final String serviceName;
        public final int vmId;
        public final String vmTier;
        public final int hostId;
        public final double startTime;
        public final double finishTime;
        public final double executionTime;
        public final double waitingTime;
        public final double cpuCost;
        public final double memCost;
        public final double storageCost;
        public final double bwCost;
        public final double totalCost;
        public final String status;

        public CloudletRecord(
                int cloudletId, String serviceName, int vmId, String vmTier, int hostId,
                double startTime, double finishTime, double executionTime, double waitingTime,
                double cpuCost, double memCost, double storageCost, double bwCost,
                double totalCost, String status) {
            this.cloudletId = cloudletId;
            this.serviceName = serviceName;
            this.vmId = vmId;
            this.vmTier = vmTier;
            this.hostId = hostId;
            this.startTime = startTime;
            this.finishTime = finishTime;
            this.executionTime = executionTime;
            this.waitingTime = waitingTime;
            this.cpuCost = cpuCost;
            this.memCost = memCost;
            this.storageCost = storageCost;
            this.bwCost = bwCost;
            this.totalCost = totalCost;
            this.status = status;
        }
    }

    public static class VmTierSummary {
        public final String tierName;
        public final int vmCount;
        public final int cloudletCount;
        public final double totalCpuCost;
        public final double totalMemCost;
        public final double totalStorageCost;
        public final double totalBwCost;
        public final double totalCost;
        public final double avgCostPerVm;
        public final double avgCostPerCloudlet;
        public final double avgExecTime;

        public VmTierSummary(
                String tierName, int vmCount, int cloudletCount,
                double totalCpuCost, double totalMemCost, double totalStorageCost, double totalBwCost,
                double totalCost, double avgCostPerVm, double avgCostPerCloudlet, double avgExecTime) {
            this.tierName = tierName;
            this.vmCount = vmCount;
            this.cloudletCount = cloudletCount;
            this.totalCpuCost = totalCpuCost;
            this.totalMemCost = totalMemCost;
            this.totalStorageCost = totalStorageCost;
            this.totalBwCost = totalBwCost;
            this.totalCost = totalCost;
            this.avgCostPerVm = avgCostPerVm;
            this.avgCostPerCloudlet = avgCostPerCloudlet;
            this.avgExecTime = avgExecTime;
        }
    }

    public final String scenarioName;
    public final String vmPolicyName;
    public final String cloudletSchedulerName;
    public final int totalCloudlets;
    public final int successfulCloudlets;
    public final int activeHosts;
    public final double avgExecutionTime;
    public final double totalExecutionTime;
    public final double avgWaitingTime;
    public final double minStartTime;
    public final double makespan;
    public final double activeExecutionWindow;
    public final double cpuUtilizationPercent;       // Active Hosts CPU Utilization over active execution window
    public final double datacenterCpuUtilPercent;    // All 4 Hosts CPU Utilization over full Makespan
    public final double totalCpuCost;
    public final double totalMemCost;
    public final double totalStorageCost;
    public final double totalBwCost;
    public final double totalCost;
    public final String hostDistribution;
    public final List<CloudletRecord> records;
    public final List<VmTierSummary> tierSummaries;

    public SimulationMetrics(
            String scenarioName, String vmPolicyName, String cloudletSchedulerName,
            int totalCloudlets, int successfulCloudlets, int activeHosts,
            double avgExecutionTime, double totalExecutionTime, double avgWaitingTime,
            double minStartTime, double makespan, double activeExecutionWindow,
            double cpuUtilizationPercent, double datacenterCpuUtilPercent,
            double totalCpuCost, double totalMemCost, double totalStorageCost, double totalBwCost,
            double totalCost, String hostDistribution,
            List<CloudletRecord> records, List<VmTierSummary> tierSummaries) {
        this.scenarioName = scenarioName;
        this.vmPolicyName = vmPolicyName;
        this.cloudletSchedulerName = cloudletSchedulerName;
        this.totalCloudlets = totalCloudlets;
        this.successfulCloudlets = successfulCloudlets;
        this.activeHosts = activeHosts;
        this.avgExecutionTime = avgExecutionTime;
        this.totalExecutionTime = totalExecutionTime;
        this.avgWaitingTime = avgWaitingTime;
        this.minStartTime = minStartTime;
        this.makespan = makespan;
        this.activeExecutionWindow = activeExecutionWindow;
        this.cpuUtilizationPercent = cpuUtilizationPercent;
        this.datacenterCpuUtilPercent = datacenterCpuUtilPercent;
        this.totalCpuCost = totalCpuCost;
        this.totalMemCost = totalMemCost;
        this.totalStorageCost = totalStorageCost;
        this.totalBwCost = totalBwCost;
        this.totalCost = totalCost;
        this.hostDistribution = hostDistribution;
        this.records = records;
        this.tierSummaries = tierSummaries;
    }
}
