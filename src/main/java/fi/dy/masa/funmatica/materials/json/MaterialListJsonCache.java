package fi.dy.masa.funmatica.materials.json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import com.google.common.collect.Iterables;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import fi.dy.masa.malilib.data.CachedTagUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fi.dy.masa.malilib.util.game.RecipeBookUtils;
import fi.dy.masa.funmatica.data.CachedTagManager;





public class MaterialListJsonCache
{

    private final List<Entry> entriesFlat;
    private final List<Entry> entriesCombined;
    private final String GATHER_KEY = "GATHER";

    public MaterialListJsonCache()
    {
        this.entriesFlat = new ArrayList<>();
        this.entriesCombined = new ArrayList<>();
    }

    




    public void putFlatEntry(Entry input)
    {
        List<Result> results = input.results();
        List<Step> steps = input.steps();

        if (!this.entriesFlat.isEmpty() && !results.isEmpty())
        {
            
            Result result = results.getFirst();

            for (int i = 0; i < this.entriesFlat.size(); i++)
            {
                Entry entry = this.entriesFlat.get(i);
                List<Result> entryResults = entry.results();

                if (!entryResults.isEmpty())
                {
                    Result resultEntry = entryResults.getFirst();
                    List<Step> entrySteps = entry.steps();

                    if (resultEntry.equals(result) &&
                        this.compareSteps(steps, entrySteps))
                    {
                        
                        this.entriesFlat.add(new Entry(input.rawItem(), input.total(), List.of(), results));
                        return;
                    }
                }
            }
        }

        
        this.entriesFlat.add(input);
    }

    




    public void putCombinedEntry(Entry input, boolean addResultTotals)
    {
        if (!this.entriesCombined.isEmpty())
        {
            Holder<Item> item = input.rawItem();
            final int total = input.total();
            List<Result> results = input.results();

            
            for (int i = 0; i < this.entriesCombined.size(); i++)
            {
                Entry entry = this.entriesCombined.get(i);

                if (entry.rawItem().equals(item))
                {
                    
                    this.entriesCombined.set(i, new Entry(item, (entry.total() + total), List.of(), this.combineResults(results, entry.results(), addResultTotals)));
                    return;
                }
            }
        }

        
        this.entriesCombined.add(new Entry(input.rawItem(), input.total(), List.of(), input.results()));
    }

    





    public List<Entry> combineUnpackedItems(Entry currentItem)
    {
        Minecraft mc = Minecraft.getInstance();
        Holder<Item> baseItem = currentItem.rawItem();
        if (baseItem == null || mc.level == null) return List.of(currentItem);

        if (CachedTagUtils.matchItemTag(CachedTagManager.UNPACKED_BLOCK_ITEMS_KEY, baseItem))
        {
            final int total = currentItem.total();
            Triple<Holder<Item>, Float, Integer> pair = MaterialListJsonOverrides.INSTANCE.matchPackingOverride(baseItem, total);
            ResourceKey<Item> ironNugget = BuiltInRegistries.ITEM.wrapAsHolder(Items.IRON_NUGGET).unwrapKey().orElseThrow();
            ResourceKey<Item> goldNugget = BuiltInRegistries.ITEM.wrapAsHolder(Items.GOLD_NUGGET).unwrapKey().orElseThrow();
            List<Entry> list = new ArrayList<>();

            
            if (baseItem.is(ironNugget.identifier()) || baseItem.is(goldNugget.identifier()))
            {
                final int floor = Mth.floor(pair.getMiddle());
                final int multiplier = pair.getRight();
                final float remainCalc = multiplier * (pair.getMiddle() - floor);
                final int remainder = Math.round(remainCalc);



                
                if (remainder > 0)
                {
                    list.addLast(new Entry(baseItem, remainder, currentItem.steps(), currentItem.results()));
                }

                
                baseItem = pair.getLeft();
                pair = MaterialListJsonOverrides.INSTANCE.matchPackingOverride(baseItem, (floor));
            }

            if (!pair.getLeft().is(baseItem.unwrapKey().orElseThrow()) && pair.getMiddle() > 0.0F)
            {
                
                final int floor = Mth.floor(pair.getMiddle());
                final int multiplier = pair.getRight();
                final float remainCalc = multiplier * (pair.getMiddle() - floor);
                final int remainder = Math.round(remainCalc);



                
                if (remainder > 0)
                {
                    list.addFirst(new Entry(baseItem, remainder, list.isEmpty() ? currentItem.steps() : List.of(), currentItem.results()));
                }

                
                if (floor > 0)
                {
                    list.addFirst(new Entry(pair.getLeft(), floor, list.isEmpty() ? currentItem.steps() : List.of(), currentItem.results()));
                }
            }

            if (list.isEmpty())
            {
                return List.of(currentItem);
            }

            return list;
        }

        return List.of(currentItem);
    }

    





    public List<Step> combineSteps(List<Step> left, List<Step> right)
    {
        List<Step> list = new ArrayList<>();
        List<Integer> ignores = new ArrayList<>();



        if (left.isEmpty() && !right.isEmpty())
        {
            return right;
        }

        for (Step entry : left)
        {
            Holder<Item> item = entry.stepItem();
            final int count = entry.count();
            boolean matched = false;


            for (int j = 0; j < right.size(); j++)
            {
                Step otherEntry = right.get(j);


                if (item.equals(otherEntry.stepItem()))
                {
                    Step newEntry = new Step(item, (count + otherEntry.count()), entry.type(), entry.category(), entry.networkId());

                    ignores.add(j);
                    list.add(newEntry);
                    matched = true;
                }
            }

            if (!matched)
            {
                list.add(entry);
            }
        }

        for (int i = 0; i < right.size(); i++)
        {
            Step entry = right.get(i);


            if (!ignores.contains(i))
            {
                list.add(entry);
            }
        }


        return list;
    }

    





    public List<Result> combineResults(List<Result> left, List<Result> right, boolean addResultTotals)
    {
        List<Result> list = new ArrayList<>();
        List<Integer> ignores = new ArrayList<>();



        if (left.isEmpty() && !right.isEmpty())
        {
            return right;
        }

        for (Result entry : left)
        {
            Holder<Item> item = entry.resultItem();
            final int count = entry.total();
            boolean matched = false;


            for (int j = 0; j < right.size(); j++)
            {
                Result otherEntry = right.get(j);


                if (item.equals(otherEntry.resultItem()))
                {
                    Result newEntry = new Result(item, addResultTotals ? (count + otherEntry.total()) : count);

                    ignores.add(j);
                    list.add(newEntry);
                    matched = true;
                }
            }

            if (!matched)
            {
                list.add(entry);
            }
        }

        for (int i = 0; i < right.size(); i++)
        {
            Result entry = right.get(i);


            if (!ignores.contains(i))
            {
                list.add(entry);
            }
        }


        return list;
    }

    public boolean isEmptyFlat() { return this.entriesFlat.isEmpty(); }

    public boolean isEmptyCombined() { return this.entriesCombined.isEmpty(); }

    public int sizeFlat() { return this.entriesFlat.size(); }

    public int sizeCombined() { return this.entriesCombined.size(); }

    public List<Entry> getEntriesFlat() { return this.entriesFlat; }

    public List<Entry> getEntriesCombined() { return this.entriesCombined; }

    public Iterable<Entry> iteratorFlat() { return Iterables.concat(this.entriesFlat); }

    public Iterable<Entry> iteratorCombined() { return Iterables.concat(this.entriesCombined); }

    public Stream<Entry> streamFlat() { return this.entriesFlat.stream(); }

    public Stream<Entry> streamCombined() { return this.entriesCombined.stream(); }

    public void clearFlat()
    {
        this.entriesFlat.clear();
    }

    public void clearCombined()
    {
        this.entriesCombined.clear();
    }

    public void clearAll()
    {
        this.clearFlat();
        this.clearCombined();
    }

    public Pair<Step, List<Step>> buildStepsBase(MaterialListJsonBase base, List<Step> lastSteps, Result result)
    {
        Holder<Item> resultItem = base.getInput();
        final int total = base.getCount();






        List<MaterialListJsonBase> requirements = new ArrayList<>();
        Step furnaceStep;
        Step stonecutterStep;
        Step recipeStep;
        Step finalStep = null;








        if (base.getMaterialsFurnace() != null)
        {
            Pair<Step, List<MaterialListJsonBase>> pair = this.buildStepsEntryEach(resultItem, base.getMaterialsFurnace(), RecipeBookUtils.Type.FURNACE);

            if (!pair.getRight().isEmpty())
            {
                requirements.addAll(pair.getRight());
            }

            furnaceStep = pair.getLeft();
            lastSteps.addFirst(furnaceStep);
        }
        if (base.getMaterialsStonecutter() != null)
        {
            Pair<Step, List<MaterialListJsonBase>> pair = this.buildStepsEntryEach(resultItem, base.getMaterialsStonecutter(), RecipeBookUtils.Type.STONECUTTER);

            if (!pair.getRight().isEmpty())
            {
                requirements.addAll(pair.getRight());
            }

            stonecutterStep = pair.getLeft();
            lastSteps.addFirst(stonecutterStep);
        }
        if (base.getMaterialsCrafting() != null)
        {
            Pair<Step, List<MaterialListJsonBase>> pair = this.buildStepsEntryEach(resultItem, base.getMaterialsCrafting(), RecipeBookUtils.Type.SHAPELESS);

            if (!pair.getRight().isEmpty())
            {
                requirements.addAll(pair.getRight());
            }

            recipeStep = pair.getLeft();
            lastSteps.addFirst(recipeStep);
        }
        if (base.getMaterialsRemaining() != null)
        {
            
            Pair<Step, List<MaterialListJsonBase>> pair = this.buildStepsEntryEach(resultItem, base.getMaterialsRemaining(), RecipeBookUtils.Type.UNKNOWN);

            if (!pair.getRight().isEmpty())
            {
                requirements.addAll(pair.getRight());
            }

            finalStep = pair.getLeft();
            lastSteps.addFirst(finalStep);
        }

        if (!requirements.isEmpty())
        {
            List<Step> list = new ArrayList<>();

            for (MaterialListJsonBase baseEach : requirements)
            {

                Pair<Step, List<Step>> pair = this.buildStepsBaseEach(baseEach, lastSteps, result);

                if (pair.getRight() != null && !pair.getRight().isEmpty())
                {
                    list = this.combineSteps(list, pair.getRight());
                }



                if (pair.getLeft() != null)
                {
                    
                    list.add(pair.getLeft());
                    lastSteps = this.combineSteps(list, lastSteps);
                    Entry entryOut = new Entry(resultItem, total, lastSteps, result != null ? List.of(result) : List.of());


                    this.putFlatEntry(entryOut);
                    this.putCombinedEntry(entryOut, true);
                    return Pair.of(null, List.of());
                }
            }
        }
        else if (finalStep != null)
        {
            Entry entryOut = new Entry(resultItem, total, lastSteps, result != null ? List.of(result) : List.of());


            this.putFlatEntry(entryOut);
            this.putCombinedEntry(entryOut, true);
            return Pair.of(null, List.of());
        }


        return Pair.of(null, List.of());
    }

    public Pair<Step, List<Step>> buildStepsBaseEach(MaterialListJsonBase base, List<Step> lastSteps, Result result)
    {
        return this.buildStepsBase(base, lastSteps, result);
    }

    public Pair<Step, List<MaterialListJsonBase>> buildStepsEntryEach(Holder<Item> resultItem, MaterialListJsonEntry materials, RecipeBookUtils.Type typeIn)
    {
        Holder<Item> stepItem = materials.getInputItem();
        final int stepCount = materials.getTotal();



        if (materials.hasOutput())
        {
            RecipeDisplayId stepNetworkId = materials.getPrimaryId();

            HashMap<RecipeDisplayId, RecipeBookCategory> stepCats = materials.getRecipeCategory();
            HashMap<RecipeDisplayId, RecipeBookUtils.Type> stepTypes = materials.getRecipeTypes();



            RecipeBookCategory category = stepCats.get(stepNetworkId);
            RecipeBookUtils.Type type = stepTypes.get(stepNetworkId);

            Step stepOut = new Step(stepItem, stepCount, type, RecipeBookUtils.getRecipeCategoryId(category), stepNetworkId.index());



            return Pair.of(stepOut, materials.getRequirements());
        }

        Step stepOut = new Step(stepItem, stepCount, typeIn, GATHER_KEY, -1);



        return Pair.of(stepOut, List.of());
    }

    public void simplifyFlatEntrySteps()
    {
        List<Step> otherSteps = new ArrayList<>();

        for (int i = 0; i < this.entriesFlat.size(); i++)
        {
            Entry entry = this.entriesFlat.get(i);
            List<Step> entrySteps = entry.steps();



            if (i == 0)
            {

                otherSteps.addAll(entrySteps);
            }





































































            if (i == 0)
            {
                continue;
            }

            if (!otherSteps.isEmpty() && this.compareSteps(entrySteps, otherSteps))
            {

                this.entriesFlat.set(i, new Entry(entry.rawItem(), entry.total(), List.of(), entry.results()));
            }
            else
            {

                otherSteps.clear();
                otherSteps.addAll(entrySteps);
            }
        }

        
        this.simplyFlatEntryResults();
    }

    private void simplyFlatEntryResults()
    {
        
        for (int i = 0; i < this.entriesFlat.size(); i++)
        {
            Entry entry = this.getEntriesFlat().get(i);
            List<Result> entryResults = entry.results();
            List<Step> entrySteps = entry.steps();

            if (!entryResults.isEmpty() && !entrySteps.isEmpty())
            {
                Result entryResult = entryResults.getFirst();

                for (int j = 0; j < this.entriesFlat.size(); j++)
                {
                    if (i == j) continue;

                    Entry otherEntry = this.entriesFlat.get(j);
                    List<Result> otherResults = otherEntry.results();
                    List<Step> otherSteps = otherEntry.steps();

                    if (!otherResults.isEmpty() && !otherSteps.isEmpty())
                    {
                        Result otherResult = otherResults.getFirst();

                        if (otherResult.equals(entryResult) &&
                            this.compareSteps(otherSteps, entrySteps))
                        {
                            

                            this.entriesFlat.set(j, new Entry(otherEntry.rawItem(), otherEntry.total(), List.of(), otherResults));
                        }
                    }
                }
            }
        }
    }

    private boolean compareSteps(List<Step> left, List<Step> right)
    {
        if (left.size() != right.size())
        {
            return false;
        }

        int lCount = 0;

        for (Step entry : left)
        {
            if (this.containsStep(entry, right))
            {
                lCount++;
            }
        }

        int rCount = 0;

        for (Step entry : right)
        {
            if (this.containsStep(entry, left))
            {
                rCount++;
            }
        }

        return lCount == rCount;
    }

    
    private boolean containsStep(Step left, List<Step> right)
    {
        for (Step step : right)
        {
            if (left.equals(step))
            {
                return true;
            }
        }

        return false;
    }

    public void repackCombinedEntries()
    {
        List<Entry> list = new ArrayList<>();

        for (Entry entry : this.entriesCombined)
        {
            list.addAll(this.combineUnpackedItems(entry));
        }

        this.clearCombined();

        for (Entry entry : list)
        {
            this.putCombinedEntry(entry, false);
        }
    }

    public record Step(Holder<Item> stepItem, Integer count, RecipeBookUtils.Type type, String category, Integer networkId)
    {
        public static final Codec<Step> CODEC = RecordCodecBuilder.create(
                inst -> inst.group(
                        Item.CODEC.fieldOf("StepItem").forGetter(get -> get.stepItem),
                        PrimitiveCodec.INT.fieldOf("StepCount").forGetter(get -> get.count),
                        RecipeBookUtils.Type.CODEC.fieldOf("RecipeType").forGetter(get -> get.type),
                        PrimitiveCodec.STRING.fieldOf("RecipeCategory").forGetter(get -> get.category),
                        PrimitiveCodec.INT.fieldOf("RecipeId").forGetter(get -> get.networkId)
                ).apply(inst, Step::new)
        );

        public boolean equals(Step otherStep)
        {
            return Objects.equals(this.stepItem(), otherStep.stepItem()) &&
                   Objects.equals(this.count(), otherStep.count()) &&
                   Objects.equals(this.type, otherStep.type()) &&
                   Objects.equals(this.category(), otherStep.category()) &&
                   Objects.equals(this.networkId(), otherStep.networkId());
        }







    }

    public record Result(Holder<Item> resultItem, Integer total)
    {
        public static final Codec<Result> CODEC = RecordCodecBuilder.create(
                inst -> inst.group(
                        Item.CODEC.fieldOf("ResultItem").forGetter(get -> get.resultItem),
                        PrimitiveCodec.INT.fieldOf("ResultTotal").forGetter(get -> get.total)
                ).apply(inst, Result::new)
        );

        public boolean equals(Result otherResult)
        {
            return Objects.equals(this.resultItem(), otherResult.resultItem()) &&
                   Objects.equals(this.total(), otherResult.total());
        }






    }

    public record Entry(Holder<Item> rawItem, Integer total, List<Step> steps, List<Result> results)
    {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(
                inst -> inst.group(
                        Item.CODEC.fieldOf("RawItem").forGetter(get -> get.rawItem),
                        PrimitiveCodec.INT.fieldOf("TotalEstimate").forGetter(get -> get.total),
                        Codec.list(Step.CODEC).fieldOf("Steps").forGetter(get -> get.steps),
                        Codec.list(Result.CODEC).fieldOf("Results").forGetter(get -> get.results)
                ).apply(inst, Entry::new)
        );















    }

    public JsonElement toFlatJson(RegistryOps<?> ops)
    {
        JsonArray arr = new JsonArray();

        if (!this.isEmptyFlat())
        {
            this.entriesFlat.forEach(
                    (entry) ->
                            arr.add((JsonElement) Entry.CODEC.encodeStart(ops, entry).getPartialOrThrow())
            );
        }

        return arr;
    }

    public JsonElement toCombinedJson(RegistryOps<?> ops)
    {
        JsonArray arr = new JsonArray();

        if (!this.isEmptyCombined())
        {
            this.entriesCombined.forEach(
                    (entry) ->
                            arr.add((JsonElement) Entry.CODEC.encodeStart(ops, entry).getPartialOrThrow())
            );
        }

        return arr;
    }
}
