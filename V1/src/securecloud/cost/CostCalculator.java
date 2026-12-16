package securecloud.cost;

import java.util.List;
import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.Vm;
import securecloud.config.SecureCloudConfig;

/**
 * Implements the four CloudSim cost equations using the simulation pricing assumptions
 * defined in SecureCloudConfig and DatacenterCharacteristics:
 *
 *   1. Cost per Second (CPU Processing Cost):
 *        CPU_Cost(i) = ExecutionTime(i) * COST_PER_SECOND * CloudletPEs(i)
 *
 *   2. Cost per Memory (Provisioned RAM Cost for VM v):
 *        VM_Mem_Cost(v) = VM_RAM_MB(v) * COST_PER_MEM
 *
 *   3. Cost per Storage (Provisioned Storage Cost for VM v):
 *        VM_Storage_Cost(v) = VM_Storage_MB(v) * COST_PER_STORAGE
 *
 *   4. Cost per Bandwidth (Provisioned Bandwidth Cost for VM v):
 *        VM_BW_Cost(v) = VM_BW_Mbps(v) * COST_PER_BW
 *
 * Fixed VM Resource Allocation to Cloudlets (Execution-Time-Weighted Amortization):
 *   For each Cloudlet i executed on VM v with total VM execution time T_v = sum(ExecTime_j):
 *        Weight(i) = ExecTime(i) / T_v   (so sum_{i in v} Weight(i) == 1.0 exactly)
 *        Mem_Cost(i)     = VM_Mem_Cost(v)     * Weight(i)
 *        Storage_Cost(i) = VM_Storage_Cost(v) * Weight(i)
 *        BW_Cost(i)      = VM_BW_Cost(v)      * Weight(i)
 *        Total_Cost(i)   = CPU_Cost(i) + Mem_Cost(i) + Storage_Cost(i) + BW_Cost(i)
 *
 * Conservation Guarantee:
 *   Because sum(Weight(i)) = 1.0 on every active VM, no fixed resource cost is duplicated
 *   or dropped, and sum(Total_Cost(i)) equals the exact total datacenter cost.
 */
public class CostCalculator {

    public static class CostBreakdown {
        public final double cpuCost;
        public final double memoryCost;
        public final double storageCost;
        public final double bandwidthCost;
        public final double totalCost;

        public CostBreakdown(double cpuCost, double memoryCost, double storageCost, double bandwidthCost) {
            this.cpuCost = cpuCost;
            this.memoryCost = memoryCost;
            this.storageCost = storageCost;
            this.bandwidthCost = bandwidthCost;
            this.totalCost = cpuCost + memoryCost + storageCost + bandwidthCost;
        }
    }

    /**
     * Calculates the 4-component cost for a single Cloudlet executed on a given VM,
     * allocating the VM's fixed provisioning costs (RAM, Storage, BW) proportionally
     * to each Cloudlet's share of total execution time on that VM.
     *
     * @param cloudlet        Finished Cloudlet
     * @param vm              VM on which the Cloudlet ran
     * @param vmTotalExecTime Sum of execution times of all Cloudlets assigned to this VM
     * @param cloudletsOnVm   Fallback count of Cloudlets assigned to this VM (if vmTotalExecTime == 0)
     * @return Detailed 4-component cost breakdown
     */
    public static CostBreakdown calculateCloudletCost(
            Cloudlet cloudlet, Vm vm, double vmTotalExecTime, int cloudletsOnVm) {
        double execTime = cloudlet.getActualCPUTime();
        double weight = (vmTotalExecTime > 0.0)
                ? (execTime / vmTotalExecTime)
                : (1.0 / Math.max(1, cloudletsOnVm));

        double cpuCost = execTime * SecureCloudConfig.COST_PER_SECOND * cloudlet.getNumberOfPes();
        double memCost = (vm.getRam() * SecureCloudConfig.COST_PER_MEM) * weight;
        double storageCost = (vm.getSize() * SecureCloudConfig.COST_PER_STORAGE) * weight;
        double bwCost = (vm.getBw() * SecureCloudConfig.COST_PER_BW) * weight;

        return new CostBreakdown(cpuCost, memCost, storageCost, bwCost);
    }

    /**
     * Calculates the fixed resource provisioning cost (RAM + Storage + BW) for one VM instance.
     */
    public static double calculateVmBaseResourceCost(Vm vm) {
        double memCost = vm.getRam() * SecureCloudConfig.COST_PER_MEM;
        double storageCost = vm.getSize() * SecureCloudConfig.COST_PER_STORAGE;
        double bwCost = vm.getBw() * SecureCloudConfig.COST_PER_BW;
        return memCost + storageCost + bwCost;
    }

    /**
     * Calculates total fixed resource provisioning cost across all VMs in the Datacenter.
     */
    public static double calculateTotalDatacenterFixedCost(List<Vm> vmList) {
        double sum = 0.0;
        for (Vm vm : vmList) {
            sum += calculateVmBaseResourceCost(vm);
        }
        return sum;
    }
}
