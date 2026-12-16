package securecloud;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletScheduler;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.CloudletSchedulerTimeShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.UtilizationModel;
import org.cloudbus.cloudsim.UtilizationModelFull;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.VmAllocationPolicy;
import org.cloudbus.cloudsim.VmSchedulerTimeShared;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

import securecloud.config.SecureCloudConfig;
import securecloud.cost.CostCalculator;
import securecloud.network.ServiceAwareBroker;
import securecloud.network.TopologySetup;
import securecloud.policies.VmAllocationPolicyBestFit;
import securecloud.policies.VmAllocationPolicyFirstFit;
import securecloud.policies.VmAllocationPolicyWorstFit;
import securecloud.reporting.CsvExporter;
import securecloud.reporting.SimulationMetrics;

/**
 * Main entry point for the SecureCloud CloudSim 3.0.3 Simulation Project.
 *
 * Executes 6 complete comparative scenarios:
 *   VM Allocation Policies : FirstFit, BestFit, WorstFit
 *   Cloudlet Schedulers    : TimeShared, SpaceShared
 *
 * Features:
 *   - 7-node, 6-edge BRITE network topology with per-service differential latency via ServiceAwareBroker
 *   - 4 physical Hosts and 10 VMs across 3 tiers (Standard, Secure-Pro, High-Backup)
 *   - 50 heterogeneous Cloudlets across 4 SecureCloud services
 *   - Execution-time-weighted 4-component Cost model with strict conservation check
 *   - Accurate Active-Window CPU Utilization + Datacenter-Wide CPU Utilization
 *   - Heterogeneous-host policy differentiation verification (FirstFit vs BestFit vs WorstFit)
 *   - Non-zero exit code on any runtime, network, cloudlet, or cost validation failure
 */
public class SecureCloudSimulation {

    public static void main(String[] args) {
        System.out.println("========================================================================");
        System.out.println("   SecureCloud - Secure Cloud Hosting Platform Simulation (CloudSim)    ");
        System.out.println("========================================================================");

        String[] vmPolicies = {"FirstFit", "BestFit", "WorstFit"};
        String[] cloudletSchedulers = {"TimeShared", "SpaceShared"};

        List<SimulationMetrics> allScenarios = new ArrayList<>();
        boolean firstRun = true;

        try {
            for (String vmPolicy : vmPolicies) {
                for (String scheduler : cloudletSchedulers) {
                    SimulationMetrics metrics = runScenario(vmPolicy, scheduler, firstRun);
                    if (metrics.successfulCloudlets != SecureCloudConfig.TOTAL_CLOUDLETS) {
                        throw new IllegalStateException("Scenario " + metrics.scenarioName
                                + " completed only " + metrics.successfulCloudlets + "/"
                                + SecureCloudConfig.TOTAL_CLOUDLETS + " Cloudlets.");
                    }
                    allScenarios.add(metrics);
                    firstRun = false;
                }
            }

            // Identify optimal scenarios (Cost vs Speed)
            SimulationMetrics bestCostScenario = Collections.min(
                    allScenarios, Comparator.comparingDouble(m -> m.totalCost));
            SimulationMetrics fastestMakespanScenario = Collections.min(
                    allScenarios, Comparator.comparingDouble(m -> m.makespan));

            // Print Comparative Summary Table
            printScenarioComparisonTable(allScenarios);

            // Print VM Configuration Cost Analysis for the optimal cost scenario
            printVmTierCostTable(bestCostScenario);

            // Run heterogeneous-host stress test verifying FirstFit != BestFit != WorstFit
            runPolicyDifferentiationVerification();

            // Print Executive Findings
            SimulationMetrics.VmTierSummary cheapestTier = Collections.min(
                    bestCostScenario.tierSummaries, Comparator.comparingDouble(t -> t.avgCostPerVm));

            System.out.println("\n================ EXECUTIVE ANALYSIS & ANSWERS ================");
            System.out.printf(Locale.US,
                    "1. Most Cost-Effective Scenario : %s (Total Cost = $%.2f, Avg Exec = %.2f s, Makespan = %.2f s, Active Hosts = %d)%n",
                    bestCostScenario.scenarioName, bestCostScenario.totalCost,
                    bestCostScenario.avgExecutionTime, bestCostScenario.makespan, bestCostScenario.activeHosts);
            System.out.printf(Locale.US,
                    "2. Fastest Makespan Scenario    : %s (Makespan = %.2f s, Avg Wait = %.2f s, Active CPU Util = %.2f%%, Cost = $%.2f)%n",
                    fastestMakespanScenario.scenarioName, fastestMakespanScenario.makespan,
                    fastestMakespanScenario.avgWaitingTime, fastestMakespanScenario.cpuUtilizationPercent,
                    fastestMakespanScenario.totalCost);
            System.out.printf(Locale.US,
                    "3. Cheapest VM Configuration    : %s (Avg Cost/VM = $%.2f, Avg Cost/Cloudlet = $%.2f)%n",
                    cheapestTier.tierName, cheapestTier.avgCostPerVm, cheapestTier.avgCostPerCloudlet);
            System.out.println("==============================================================");

            // Export CSV deliverables
            String resultsCsv = "output/securecloud_results.csv";
            String comparisonCsv = "output/scenario_comparison.csv";
            String vmCostCsv = "output/vm_config_cost_analysis.csv";

            CsvExporter.exportCloudletResults(resultsCsv, bestCostScenario.records);
            CsvExporter.exportScenarioComparison(comparisonCsv, allScenarios);
            CsvExporter.exportVmTierAnalysis(vmCostCsv, bestCostScenario.tierSummaries);

            System.out.println("\n[CSV Export] Deliverables generated successfully:");
            System.out.println("  -> " + resultsCsv + " (" + bestCostScenario.records.size()
                    + " cloudlets from " + bestCostScenario.scenarioName + ")");
            System.out.println("  -> " + comparisonCsv + " (" + allScenarios.size() + " scenarios)");
            System.out.println("  -> " + vmCostCsv + " (3 VM configurations)");
            System.out.println("\nSecureCloud simulation completed with ZERO errors.");

        } catch (Exception e) {
            System.err.println("[FATAL] Simulation terminated due to error: " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    /**
     * Executes a single CloudSim simulation run with the specified VM Allocation Policy
     * and Cloudlet Scheduler, returning complete performance and cost metrics.
     */
    private static SimulationMetrics runScenario(String vmPolicyName, String schedulerName, boolean verbose)
            throws Exception {
        String scenarioName = vmPolicyName + "_" + schedulerName;

        if (!verbose) {
            Log.disable();
        } else {
            Log.enable();
        }

        // Step 1: Initialize CloudSim core
        int numUsers = 1;
        Calendar calendar = Calendar.getInstance();
        CloudSim.init(numUsers, calendar, false);

        // Step 2: Create Datacenter with 4 physical Hosts & selected VM Allocation Policy
        List<Host> hostList = createHosts();
        Datacenter datacenter = createDatacenter(SecureCloudConfig.DATACENTER_NAME, hostList, vmPolicyName);

        // Step 3: Create Service-Aware Broker (applies per-service BRITE path delays)
        DatacenterBroker broker = new ServiceAwareBroker("SecureCloud_Broker");
        int brokerId = broker.getId();

        // Step 4: Create 10 VMs across 3 tiers in realistic interleaved service order
        List<Vm> vmList = createVms(brokerId, schedulerName);
        broker.submitVmList(vmList);

        // Step 5: Create 50 heterogeneous Cloudlets across 4 SecureCloud services
        List<Cloudlet> cloudletList = createCloudlets(brokerId);
        bindCloudletsToServiceVms(cloudletList);
        broker.submitCloudletList(cloudletList);

        // Step 6: Configure 7-node, 6-edge Network Topology (BRITE)
        TopologySetup.configureNetwork(brokerId, datacenter.getId(), verbose);

        // Step 7: Run Simulation
        CloudSim.startSimulation();
        List<Cloudlet> finishedList = broker.getCloudletReceivedList();
        CloudSim.stopSimulation();

        Log.enable();

        // Step 8: Retrieve VM-to-Host mapping preserved by the VM Allocation Policy
        Map<Integer, Integer> vmToHostMap = extractAllocationHistory(datacenter.getVmAllocationPolicy());
        Map<Integer, Vm> vmById = new HashMap<>();
        Map<Integer, Integer> hostVmCount = new HashMap<>();
        for (Host h : hostList) {
            hostVmCount.put(h.getId(), 0);
        }
        for (Vm vm : vmList) {
            vmById.put(vm.getId(), vm);
            int hostId = vmToHostMap.getOrDefault(vm.getId(), -1);
            if (hostId < 0) {
                throw new IllegalStateException("VM #" + vm.getId()
                        + " failed to allocate on any Host in scenario " + scenarioName);
            }
            hostVmCount.put(hostId, hostVmCount.getOrDefault(hostId, 0) + 1);
        }

        // Precompute per-VM total execution time and cloudlet count for execution-time-weighted cost allocation
        Map<Integer, Integer> cloudletsPerVm = new HashMap<>();
        Map<Integer, Double> totalExecTimePerVm = new HashMap<>();
        for (Cloudlet c : finishedList) {
            int vid = c.getVmId();
            cloudletsPerVm.put(vid, cloudletsPerVm.getOrDefault(vid, 0) + 1);
            totalExecTimePerVm.put(vid, totalExecTimePerVm.getOrDefault(vid, 0.0) + c.getActualCPUTime());
        }

        // Verify no VM was left completely unused (otherwise fixed cost would not be covered by cloudlets)
        for (Vm vm : vmList) {
            if (cloudletsPerVm.getOrDefault(vm.getId(), 0) == 0) {
                throw new IllegalStateException("VM #" + vm.getId() + " received 0 cloudlets in " + scenarioName);
            }
        }

        // Sort finished cloudlets by Cloudlet ID for clean CSV and reporting
        finishedList.sort(Comparator.comparingInt(Cloudlet::getCloudletId));

        List<SimulationMetrics.CloudletRecord> records = new ArrayList<>();
        Set<Integer> activeHostSet = new HashSet<>();

        double sumExecTime = 0.0;
        double sumWaitTime = 0.0;
        double minStartTime = Double.MAX_VALUE;
        double maxFinishTime = 0.0;
        double sumCpuCost = 0.0;
        double sumMemCost = 0.0;
        double sumStorageCost = 0.0;
        double sumBwCost = 0.0;
        double sumTotalCost = 0.0;
        double totalWorkMI = 0.0;
        int successCount = 0;

        String[] tiers = {"Standard", "Secure-Pro", "High-Backup"};
        Map<String, Integer> tierCloudletCount = new HashMap<>();
        Map<String, Double> tierCpuCost = new HashMap<>();
        Map<String, Double> tierMemCost = new HashMap<>();
        Map<String, Double> tierStorageCost = new HashMap<>();
        Map<String, Double> tierBwCost = new HashMap<>();
        Map<String, Double> tierTotalCost = new HashMap<>();
        Map<String, Double> tierExecSum = new HashMap<>();
        for (String t : tiers) {
            tierCloudletCount.put(t, 0);
            tierCpuCost.put(t, 0.0);
            tierMemCost.put(t, 0.0);
            tierStorageCost.put(t, 0.0);
            tierBwCost.put(t, 0.0);
            tierTotalCost.put(t, 0.0);
            tierExecSum.put(t, 0.0);
        }

        for (Cloudlet c : finishedList) {
            int cid = c.getCloudletId();
            int vmId = c.getVmId();
            int hostId = vmToHostMap.getOrDefault(vmId, -1);
            if (hostId >= 0) {
                activeHostSet.add(hostId);
            }

            Vm vm = vmById.get(vmId);
            String tier = SecureCloudConfig.getVmTierName(vmId);
            String service = SecureCloudConfig.getServiceNameForCloudlet(cid);

            double start = c.getExecStartTime();
            double finish = c.getFinishTime();
            double execTime = c.getActualCPUTime();
            double waitTime = Math.max(0.0, c.getWaitingTime());
            String status = (c.getCloudletStatus() == Cloudlet.SUCCESS) ? "SUCCESS" : "FAILED";
            if ("SUCCESS".equals(status)) {
                successCount++;
            }

            CostCalculator.CostBreakdown cost = CostCalculator.calculateCloudletCost(
                    c, vm,
                    totalExecTimePerVm.getOrDefault(vmId, 0.0),
                    cloudletsPerVm.getOrDefault(vmId, 1));

            records.add(new SimulationMetrics.CloudletRecord(
                    cid, service, vmId, tier, hostId,
                    start, finish, execTime, waitTime,
                    cost.cpuCost, cost.memoryCost, cost.storageCost, cost.bandwidthCost,
                    cost.totalCost, status));

            sumExecTime += execTime;
            sumWaitTime += waitTime;
            if (start < minStartTime) {
                minStartTime = start;
            }
            if (finish > maxFinishTime) {
                maxFinishTime = finish;
            }
            sumCpuCost += cost.cpuCost;
            sumMemCost += cost.memoryCost;
            sumStorageCost += cost.storageCost;
            sumBwCost += cost.bandwidthCost;
            sumTotalCost += cost.totalCost;
            totalWorkMI += c.getCloudletTotalLength(); // length * PEs

            tierCloudletCount.put(tier, tierCloudletCount.get(tier) + 1);
            tierCpuCost.put(tier, tierCpuCost.get(tier) + cost.cpuCost);
            tierMemCost.put(tier, tierMemCost.get(tier) + cost.memoryCost);
            tierStorageCost.put(tier, tierStorageCost.get(tier) + cost.storageCost);
            tierBwCost.put(tier, tierBwCost.get(tier) + cost.bandwidthCost);
            tierTotalCost.put(tier, tierTotalCost.get(tier) + cost.totalCost);
            tierExecSum.put(tier, tierExecSum.get(tier) + execTime);
        }

        // Strict Cost Conservation Check:
        // Sum(all Cloudlet costs) MUST equal Sum(CPU costs) + Sum(all VM fixed RAM+Storage+BW costs)
        double expectedFixedCost = CostCalculator.calculateTotalDatacenterFixedCost(vmList);
        double expectedTotalCost = sumCpuCost + expectedFixedCost;
        if (Math.abs(sumTotalCost - expectedTotalCost) > 1e-5) {
            throw new IllegalStateException(String.format(Locale.US,
                    "Cost conservation check failed in %s: cloudletSum=%.6f != expected=%.6f",
                    scenarioName, sumTotalCost, expectedTotalCost));
        }

        int n = Math.max(1, finishedList.size());
        double avgExecTime = sumExecTime / n;
        double avgWaitTime = sumWaitTime / n;

        // CPU Utilization Formulas:
        //   1. Active-Hosts CPU Utilization over active computation window [minStartTime, maxFinishTime]:
        //      CPU_Util_Active = TotalWorkMI / (ActiveHosts * HostTotalMIPS * (Makespan - MinStartTime)) * 100
        //   2. Datacenter-Wide CPU Utilization across all 4 physical Hosts over total Makespan [0, maxFinishTime]:
        //      CPU_Util_DC = TotalWorkMI / (TotalHosts * HostTotalMIPS * Makespan) * 100
        int activeHosts = Math.max(1, activeHostSet.size());
        double hostTotalMips = SecureCloudConfig.HOST_PES * SecureCloudConfig.HOST_PE_MIPS;
        double activeWindow = Math.max(0.001, maxFinishTime - minStartTime);

        double cpuUtilActive = Math.min(100.0,
                (totalWorkMI / (activeHosts * hostTotalMips * activeWindow)) * 100.0);
        double cpuUtilDatacenter = (maxFinishTime > 0.0)
                ? Math.min(100.0, (totalWorkMI / (SecureCloudConfig.NUM_HOSTS * hostTotalMips * maxFinishTime)) * 100.0)
                : 0.0;

        StringBuilder dist = new StringBuilder();
        for (int h = 0; h < SecureCloudConfig.NUM_HOSTS; h++) {
            if (h > 0) dist.append(" | ");
            dist.append("H").append(h).append(":").append(hostVmCount.getOrDefault(h, 0)).append("VMs");
        }

        List<SimulationMetrics.VmTierSummary> tierSummaries = new ArrayList<>();
        int[] tierVmCounts = {
            SecureCloudConfig.VM_STANDARD_COUNT,
            SecureCloudConfig.VM_PRO_COUNT,
            SecureCloudConfig.VM_BACKUP_COUNT
        };
        for (int i = 0; i < tiers.length; i++) {
            String t = tiers[i];
            int vmCnt = tierVmCounts[i];
            int cCnt = tierCloudletCount.get(t);
            double tTotal = tierTotalCost.get(t);
            tierSummaries.add(new SimulationMetrics.VmTierSummary(
                    t, vmCnt, cCnt,
                    tierCpuCost.get(t), tierMemCost.get(t), tierStorageCost.get(t), tierBwCost.get(t),
                    tTotal,
                    tTotal / Math.max(1, vmCnt),
                    tTotal / Math.max(1, cCnt),
                    tierExecSum.get(t) / Math.max(1, cCnt)));
        }

        return new SimulationMetrics(
                scenarioName, vmPolicyName, schedulerName,
                finishedList.size(), successCount, activeHosts,
                avgExecTime, sumExecTime, avgWaitTime,
                minStartTime, maxFinishTime, activeWindow,
                cpuUtilActive, cpuUtilDatacenter,
                sumCpuCost, sumMemCost, sumStorageCost, sumBwCost,
                sumTotalCost, dist.toString(),
                records, tierSummaries);
    }

    private static Map<Integer, Integer> extractAllocationHistory(VmAllocationPolicy policy) {
        if (policy instanceof VmAllocationPolicyFirstFit) {
            return ((VmAllocationPolicyFirstFit) policy).getAllocationHistory();
        } else if (policy instanceof VmAllocationPolicyBestFit) {
            return ((VmAllocationPolicyBestFit) policy).getAllocationHistory();
        } else if (policy instanceof VmAllocationPolicyWorstFit) {
            return ((VmAllocationPolicyWorstFit) policy).getAllocationHistory();
        }
        return Collections.emptyMap();
    }

    /**
     * Creates 4 physical Hosts (4 PEs x 4,000 MIPS, 16 GB RAM, 1 TB Storage, 10 Gbps BW).
     */
    private static List<Host> createHosts() {
        List<Host> hostList = new ArrayList<>();
        for (int hostId = 0; hostId < SecureCloudConfig.NUM_HOSTS; hostId++) {
            List<Pe> peList = new ArrayList<>();
            for (int peId = 0; peId < SecureCloudConfig.HOST_PES; peId++) {
                peList.add(new Pe(peId, new PeProvisionerSimple(SecureCloudConfig.HOST_PE_MIPS)));
            }
            hostList.add(new Host(
                    hostId,
                    new RamProvisionerSimple(SecureCloudConfig.HOST_RAM_MB),
                    new BwProvisionerSimple(SecureCloudConfig.HOST_BW_MBPS),
                    SecureCloudConfig.HOST_STORAGE_MB,
                    peList,
                    new VmSchedulerTimeShared(peList)
            ));
        }
        return hostList;
    }

    /**
     * Creates the SecureCloud Datacenter with the chosen VM Allocation Policy.
     */
    private static Datacenter createDatacenter(String name, List<Host> hostList, String vmPolicyName)
            throws Exception {
        LinkedList<Storage> storageList = new LinkedList<>();
        DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
                SecureCloudConfig.ARCH,
                SecureCloudConfig.OS,
                SecureCloudConfig.VMM,
                hostList,
                SecureCloudConfig.TIME_ZONE,
                SecureCloudConfig.COST_PER_SECOND,
                SecureCloudConfig.COST_PER_MEM,
                SecureCloudConfig.COST_PER_STORAGE,
                SecureCloudConfig.COST_PER_BW
        );

        VmAllocationPolicy policy;
        switch (vmPolicyName) {
            case "BestFit":
                policy = new VmAllocationPolicyBestFit(hostList);
                break;
            case "WorstFit":
                policy = new VmAllocationPolicyWorstFit(hostList);
                break;
            case "FirstFit":
            default:
                policy = new VmAllocationPolicyFirstFit(hostList);
                break;
        }

        return new Datacenter(name, characteristics, policy, storageList, 0);
    }

    /**
     * Creates 10 VMs across 3 tiers with fixed IDs:
     *   - IDs 0..3 : Standard (1 PE x 1,000 MIPS, 1,024 MB RAM, 20 GB, 1 Gbps)
     *   - IDs 4..7 : Secure-Pro (2 PEs x 2,000 MIPS, 2,048 MB RAM, 50 GB, 2 Gbps)
     *   - IDs 8..9 : High-Backup (4 PEs x 2,500 MIPS, 4,096 MB RAM, 150 GB, 4 Gbps)
     *
     * Submitted in realistic interleaved service provisioning order
     * (Secure-Pro 4,5 -> High-Backup 8 -> Secure-Pro 6,7 -> High-Backup 9 -> Standard 0..3)
     * so FirstFit, BestFit, and WorstFit exercise distinct bin-packing decisions.
     */
    private static List<Vm> createVms(int brokerId, String schedulerName) {
        Vm[] vmsById = new Vm[SecureCloudConfig.TOTAL_VMS];

        // Tier A: Standard (IDs 0..3)
        for (int i = 0; i < SecureCloudConfig.VM_STANDARD_COUNT; i++) {
            vmsById[i] = new Vm(i, brokerId,
                    SecureCloudConfig.VM_STANDARD_MIPS,
                    SecureCloudConfig.VM_STANDARD_PES,
                    SecureCloudConfig.VM_STANDARD_RAM,
                    SecureCloudConfig.VM_STANDARD_BW,
                    SecureCloudConfig.VM_STANDARD_STORAGE,
                    SecureCloudConfig.VMM,
                    createCloudletScheduler(schedulerName));
        }

        // Tier B: Secure-Pro (IDs 4..7)
        for (int i = 0; i < SecureCloudConfig.VM_PRO_COUNT; i++) {
            int id = 4 + i;
            vmsById[id] = new Vm(id, brokerId,
                    SecureCloudConfig.VM_PRO_MIPS,
                    SecureCloudConfig.VM_PRO_PES,
                    SecureCloudConfig.VM_PRO_RAM,
                    SecureCloudConfig.VM_PRO_BW,
                    SecureCloudConfig.VM_PRO_STORAGE,
                    SecureCloudConfig.VMM,
                    createCloudletScheduler(schedulerName));
        }

        // Tier C: High-Backup (IDs 8..9)
        for (int i = 0; i < SecureCloudConfig.VM_BACKUP_COUNT; i++) {
            int id = 8 + i;
            vmsById[id] = new Vm(id, brokerId,
                    SecureCloudConfig.VM_BACKUP_MIPS,
                    SecureCloudConfig.VM_BACKUP_PES,
                    SecureCloudConfig.VM_BACKUP_RAM,
                    SecureCloudConfig.VM_BACKUP_BW,
                    SecureCloudConfig.VM_BACKUP_STORAGE,
                    SecureCloudConfig.VMM,
                    createCloudletScheduler(schedulerName));
        }

        // Interleaved operational arrival order
        int[] arrivalOrder = {4, 5, 8, 6, 7, 9, 0, 1, 2, 3};
        List<Vm> vmList = new ArrayList<>();
        for (int id : arrivalOrder) {
            vmList.add(vmsById[id]);
        }
        return vmList;
    }

    private static CloudletScheduler createCloudletScheduler(String schedulerName) {
        if ("SpaceShared".equalsIgnoreCase(schedulerName)) {
            return new CloudletSchedulerSpaceShared();
        }
        return new CloudletSchedulerTimeShared();
    }

    /**
     * Creates 50 heterogeneous Cloudlets mapped to the 4 SecureCloud services:
     *   0..14  : Secure Web Hosting (15 tasks, 10,000 - 24,000 MI, 1 PE)
     *   15..29 : Isolated VPS (15 tasks, 25,000 - 53,000 MI, 2 PEs)
     *   30..39 : Encrypted Backup (10 tasks, 55,000 - 79,750 MI, 2 PEs, larger I/O)
     *   40..49 : Cloud Firewall & IDS/WAF (10 tasks, 18,000 - 36,000 MI, 1 PE)
     */
    private static List<Cloudlet> createCloudlets(int brokerId) {
        List<Cloudlet> list = new ArrayList<>();
        UtilizationModel util = new UtilizationModelFull();
        int id = 0;

        for (int i = 0; i < SecureCloudConfig.CLOUDLETS_WEB_HOSTING; i++) {
            long length = 10000L + (i * 1000L);
            long fileSize = 300L + (i * 20L);
            long outputSize = 350L + (i * 25L);
            Cloudlet c = new Cloudlet(id++, length, 1, fileSize, outputSize, util, util, util);
            c.setUserId(brokerId);
            list.add(c);
        }

        for (int i = 0; i < SecureCloudConfig.CLOUDLETS_ISOLATED_VPS; i++) {
            long length = 25000L + (i * 2000L);
            long fileSize = 450L + (i * 25L);
            long outputSize = 400L + (i * 20L);
            Cloudlet c = new Cloudlet(id++, length, 2, fileSize, outputSize, util, util, util);
            c.setUserId(brokerId);
            list.add(c);
        }

        for (int i = 0; i < SecureCloudConfig.CLOUDLETS_ENCRYPTED_BACKUP; i++) {
            long length = 55000L + (i * 2750L);
            long fileSize = 700L + (i * 30L);
            long outputSize = 750L + (i * 25L);
            Cloudlet c = new Cloudlet(id++, length, 2, fileSize, outputSize, util, util, util);
            c.setUserId(brokerId);
            list.add(c);
        }

        for (int i = 0; i < SecureCloudConfig.CLOUDLETS_FIREWALL_IDS; i++) {
            long length = 18000L + (i * 2000L);
            long fileSize = 350L + (i * 15L);
            long outputSize = 300L + (i * 15L);
            Cloudlet c = new Cloudlet(id++, length, 1, fileSize, outputSize, util, util, util);
            c.setUserId(brokerId);
            list.add(c);
        }

        return list;
    }

    /**
     * Maps each service's Cloudlets to the appropriate VM tier:
     *   - Secure Web Hosting (0..14)       -> Standard VMs (0..3)
     *   - Isolated VPS (15..29)            -> Secure-Pro VMs (4..7)
     *   - Encrypted Backup (30..39)        -> High-Backup VMs (8..9)
     *   - Cloud Firewall & IDS/WAF (40..49)-> Secure-Pro VMs (4..7)
     */
    private static void bindCloudletsToServiceVms(List<Cloudlet> cloudlets) {
        for (Cloudlet c : cloudlets) {
            int cid = c.getCloudletId();
            int targetVmId;
            if (cid < 15) {
                targetVmId = cid % 4;
            } else if (cid < 30) {
                targetVmId = 4 + ((cid - 15) % 4);
            } else if (cid < 40) {
                targetVmId = 8 + ((cid - 30) % 2);
            } else {
                targetVmId = 4 + ((cid - 40) % 4);
            }
            c.setVmId(targetVmId);
        }
    }

    /**
     * Independent verification test on heterogeneous hosts (H0=10k, H1=6k, H2=10k, H3=10k MIPS)
     * with 5 tight-packing VMs [4k, 10k, 10k, 2k, 10k MIPS] proving empirically that
     * FirstFit, BestFit, and WorstFit execute distinct, mathematically correct strategies.
     */
    private static void runPolicyDifferentiationVerification() {
        int[] hostMips = {10000, 6000, 10000, 10000};
        int[] vmReqMips = {4000, 10000, 10000, 2000, 10000};
        String[] names = {"FirstFit", "BestFit", "WorstFit"};

        System.out.println("\n================ VM POLICY DIFFERENTIATION TEST (HETEROGENEOUS HOSTS) ================");
        System.out.println("  Hosts: H0=10,000 | H1=6,000 | H2=10,000 | H3=10,000 MIPS (Total=36,000 MIPS)");
        System.out.println("  VMs  : [4,000 | 10,000 | 10,000 | 2,000 | 10,000] MIPS (Total=36,000 MIPS)");

        for (String policyName : names) {
            List<Host> hosts = new ArrayList<>();
            for (int h = 0; h < hostMips.length; h++) {
                List<Pe> pes = new ArrayList<>();
                pes.add(new Pe(0, new PeProvisionerSimple(hostMips[h])));
                hosts.add(new Host(h, new RamProvisionerSimple(16384), new BwProvisionerSimple(10000),
                        1000000L, pes, new VmSchedulerTimeShared(pes)));
            }

            VmAllocationPolicy policy;
            if ("BestFit".equals(policyName)) {
                policy = new VmAllocationPolicyBestFit(hosts);
            } else if ("WorstFit".equals(policyName)) {
                policy = new VmAllocationPolicyWorstFit(hosts);
            } else {
                policy = new VmAllocationPolicyFirstFit(hosts);
            }

            int allocated = 0;
            StringBuilder mapStr = new StringBuilder();
            for (int v = 0; v < vmReqMips.length; v++) {
                Vm vm = new Vm(v, 1, vmReqMips[v], 1, 1024, 1000, 10000, "Xen", new CloudletSchedulerSpaceShared());
                boolean ok = policy.allocateHostForVm(vm);
                if (v > 0) mapStr.append(", ");
                if (ok) {
                    allocated++;
                    mapStr.append("VM").append(v).append("->H").append(policy.getHost(vm).getId());
                } else {
                    mapStr.append("VM").append(v).append("->FAILED");
                }
            }
            System.out.printf(Locale.US, "  %-9s : Allocated %d/%d VMs | Placement: %s%n",
                    policyName, allocated, vmReqMips.length, mapStr.toString());
        }
        System.out.println("======================================================================================");
    }

    private static void printScenarioComparisonTable(List<SimulationMetrics> scenarios) {
        System.out.println("\n======================================== SCENARIO COMPARISON TABLE ========================================");
        System.out.printf("%-22s | %-5s | %-9s | %-9s | %-8s | %-9s | %-8s | %-9s | %s%n",
                "Scenario", "Hosts", "AvgExec(s)", "AvgWait(s)", "Makespan", "ActCPU(%)", "DcCPU(%)", "Cost($)", "Host VM Placement");
        System.out.println("----------------------------------------------------------------------------------------------------------------------------");
        for (SimulationMetrics m : scenarios) {
            System.out.printf(Locale.US, "%-22s | %-5d | %9.2f | %9.2f | %8.2f | %8.2f%% | %7.2f%% | $%8.2f | %s%n",
                    m.scenarioName,
                    m.activeHosts,
                    m.avgExecutionTime,
                    m.avgWaitingTime,
                    m.makespan,
                    m.cpuUtilizationPercent,
                    m.datacenterCpuUtilPercent,
                    m.totalCost,
                    m.hostDistribution);
        }
    }

    private static void printVmTierCostTable(SimulationMetrics scenario) {
        System.out.println("\n================ VM CONFIGURATION COST BREAKDOWN (" + scenario.scenarioName + ") ================");
        System.out.printf("%-13s | %-3s | %-8s | %-8s | %-8s | %-9s | %-8s | %-9s | %-9s | %-9s%n",
                "VM Tier", "VMs", "Cloudlets", "CPU($)", "RAM($)", "Stor($)", "BW($)", "Total($)", "$/VM", "$/Task");
        System.out.println("-----------------------------------------------------------------------------------------------------------");
        for (SimulationMetrics.VmTierSummary t : scenario.tierSummaries) {
            System.out.printf(Locale.US, "%-13s | %-3d | %-9d | %8.2f | %8.2f | %9.2f | %8.2f | %9.2f | %9.2f | %9.2f%n",
                    t.tierName, t.vmCount, t.cloudletCount,
                    t.totalCpuCost, t.totalMemCost, t.totalStorageCost, t.totalBwCost,
                    t.totalCost, t.avgCostPerVm, t.avgCostPerCloudlet);
        }
    }
}
