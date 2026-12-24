<script lang="ts" setup>
import ContentLink from '@/features/content/ContentLink.vue'
/** 编队概览与收藏投影分开读取；批量放生必须逐只勾选，并在确认前复制名单。 */
import {computed, ref} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {IonButton, IonIcon} from '@ionic/vue'
import {chevronForwardOutline, lockClosedOutline} from 'ionicons/icons'
import AppPage from '@/shared/ui/AppPage.vue'
import AppNotice from '@/shared/ui/AppNotice.vue'
import AppSheet from '@/shared/ui/AppSheet.vue'
import ReleaseSheet from '@/features/creature/ReleaseSheet.vue'
import CreaturePortrait from '@/features/creature/CreaturePortrait.vue'
import {useCreature, useEncyclopedia} from '@/features/creature/queries'
import {usePlacement} from '@/features/creature/actions'
import {useWorld} from '@/features/world/queries'
import type {OwnedCreature} from '@/features/creature/types'
import {usePageActive} from '@/shared/usePageActive'
import {usePageCategory} from '@/app/pageState'

const active = usePageActive(),
  router = useRouter()
const creatures = useCreature(active),
  world = useWorld(),
  encyclopedia = useEncyclopedia(active)
const placement = usePlacement()
const comparedSpecies = ref<string[]>([])
const comparisonOpen = ref(false)
const search = ref('')
const elementFilter = ref('ALL')
const collectionFilter = ref('ALL')
const selectedEntry = ref<NonNullable<typeof encyclopedia.data.value>[number]>()
const selectedOpen = computed({
  get: () => Boolean(selectedEntry.value),
  set: (value) => {
    if (!value) selectedEntry.value = undefined
  },
})
const compared = computed(
  () => encyclopedia.data.value?.filter((entry) => comparedSpecies.value.includes(entry.species)) ?? [],
)
const filteredEntries = computed(
  () =>
    encyclopedia.data.value?.filter((entry) => {
      const matchesSearch = !search.value || entry.name.toLowerCase().includes(search.value.trim().toLowerCase())
      const matchesElement = elementFilter.value === 'ALL' || entry.element === elementFilter.value
      const matchesCollection =
        collectionFilter.value === 'ALL' ||
        (collectionFilter.value === 'COLLECTED' ? entry.collected : !entry.collected)
      return matchesSearch && matchesElement && matchesCollection
    }) ?? [],
)
const elements = computed(() => [...new Set((encyclopedia.data.value ?? []).map((entry) => entry.element))])
const comparisonDimensions = [
  {key: 'health', name: '生命'},
  {key: 'mana', name: '魔力'},
  {key: 'physicalAttack', name: '物攻'},
  {key: 'magicAttack', name: '法攻'},
  {key: 'physicalDefense', name: '物防'},
  {key: 'magicDefense', name: '法防'},
  {key: 'speed', name: '速度'},
] as const
const category = usePageCategory('companions', 'party')
const route = useRoute()
const standaloneEncyclopedia = computed(() => route.path === '/encyclopedia')
const tab = computed({
    get: () => (standaloneEncyclopedia.value ? 'encyclopedia' : category.value),
    set: (value) => {
      category.value = value
    },
  }),
  selected = ref<string[]>([]),
  releasing = ref<OwnedCreature[] | null>(null)
const shown = computed(
  () =>
    creatures.data.value?.filter((pet) =>
      tab.value === 'storage' ? pet.partyPosition >= 100 : pet.partyPosition < 100,
    ) ?? [],
)
const capacity = computed(() => 5 + Math.floor((world.data.value?.character?.level ?? 1) / 10))
const atCenter = computed(() =>
  world.data.value?.content.places
    .find((place) => place.id === world.data.value?.character?.location)
    ?.services.includes('STORAGE'),
)

function positionName(position: number) {
  return ['第一出战位', '第二出战位', '第一替补位', '第二替补位'][position] ?? (position >= 100 ? '仓库' : '携带')
}

function selectCategory(category: string) {
  if (category === 'encyclopedia') {
    void router.push('/encyclopedia')
    return
  }
  tab.value = category
  selected.value = []
}

function confirmRelease() {
  releasing.value = (creatures.data.value ?? [])
    .filter((pet) => selected.value.includes(pet.id))
    .map((pet) => ({
      ...pet,
      skills: [...pet.skills],
    }))
}
</script>
<template>
  <AppPage
    :scroll-key="`companions:${tab}`"
    :tab="standaloneEncyclopedia ? '/encyclopedia' : '/companions'"
    :title="standaloneEncyclopedia ? '图鉴' : '伙伴'"
  >
    <div v-if="!standaloneEncyclopedia" aria-label="伙伴分类" class="segments">
      <button
        v-for="item in [
          {id: 'party', name: '随身'},
          {id: 'storage', name: '仓库'},
          {id: 'encyclopedia', name: '图鉴'},
        ]"
        :key="item.id"
        :aria-pressed="tab === item.id"
        @click="selectCategory(item.id)"
      >
        {{ item.name }}
      </button>
    </div>
    <AppNotice v-if="creatures.error.value || encyclopedia.error.value || placement.error.value" tone="danger">
      {{ creatures.error.value?.message || encyclopedia.error.value?.message || placement.error.value }}
    </AppNotice>
    <template v-if="tab === 'encyclopedia'">
      <div class="encyclopedia-summary">
        <strong
          >已收集 {{ encyclopedia.data.value?.filter((entry) => entry.collected).length ?? 0 }} /
          {{ encyclopedia.data.value?.length ?? 0 }}</strong
        >
        <IonButton
          v-if="encyclopedia.data.value?.some((entry) => entry.collected && !entry.rewarded)"
          :disabled="placement.busy.value"
          fill="clear"
          size="small"
          @click="placement.claimCollection()"
          >领取可用奖励</IonButton
        >
      </div>
      <div class="encyclopedia-filters">
        <label class="form-field">搜索<input v-model="search" placeholder="搜索幻兽名称" /></label>
        <label class="form-field"
          >元素<select v-model="elementFilter">
            <option value="ALL">全部元素</option>
            <option v-for="element in elements" :key="element" :value="element">{{ element }}</option>
          </select></label
        >
        <label class="form-field"
          >状态<select v-model="collectionFilter">
            <option value="ALL">全部状态</option>
            <option value="COLLECTED">已收集</option>
            <option value="MISSING">未收集</option>
          </select></label
        >
      </div>
      <p v-if="!filteredEntries.length" class="empty">没有符合条件的幻兽。</p>
      <IonButton v-if="compared.length" fill="outline" @click="comparisonOpen = true"
        >查看七维对比（{{ compared.length }}）</IonButton
      >
      <button
        v-for="entry in filteredEntries"
        :key="entry.species"
        class="encyclopedia-card"
        @click="selectedEntry = entry"
      >
        <CreaturePortrait :source="entry.image" :name="entry.name" />
        <span
          ><strong>{{ entry.name }}</strong
          ><small
            >{{ entry.element }} · {{ entry.collected ? `已收集 · 持有 ${entry.owned}` : '尚未收集' }}</small
          ></span
        >
        <IonIcon :icon="chevronForwardOutline" />
      </button>
      <AppSheet v-model="selectedOpen" :title="selectedEntry?.name ?? '幻兽详情'">
        <template v-if="selectedEntry">
          <CreaturePortrait :source="selectedEntry.image" :name="selectedEntry.name" />
          <p>
            {{ selectedEntry.element }} ·
            {{ selectedEntry.collected ? `图鉴已解锁 · 持有 ${selectedEntry.owned} 只` : '尚未解锁' }}
          </p>
          <p>{{ selectedEntry.description }}</p>
          <h3>特性</h3>
          <p v-for="ability in selectedEntry.abilities" :key="ability.slot">
            {{ ability.slot === 'H' ? '隐藏' : '普通' }}：{{ ability.name }}
            <ContentLink kind="ability" :code="ability.name" name="查看详情" />
          </p>
          <IonButton
            :disabled="comparedSpecies.length >= 4 && !comparedSpecies.includes(selectedEntry.species)"
            fill="outline"
            @click="
              comparedSpecies = comparedSpecies.includes(selectedEntry.species)
                ? comparedSpecies.filter((species) => species !== selectedEntry!.species)
                : [...comparedSpecies, selectedEntry!.species]
            "
          >
            {{ comparedSpecies.includes(selectedEntry.species) ? '移出对比' : '加入对比' }}
          </IonButton>
        </template>
      </AppSheet>
      <AppSheet v-model="comparisonOpen" title="七维对比">
        <p>统一按 50 级成长公式计算，不计特性、技能、装备和战斗状态。</p>
        <div class="comparison-scroll">
          <table aria-label="50级幻兽七维对比">
            <tbody>
              <tr v-for="dimension in comparisonDimensions" :key="dimension.key">
                <th>{{ dimension.name }}</th>
                <td v-for="entry in compared" :key="entry.species">
                  {{ entry.name }} {{ entry.comparisonStats[dimension.key] }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </AppSheet>
    </template>
    <template v-else>
      <template v-if="tab === 'party'"
        ><h2>出战编队</h2>
        <div class="formation">
          <button
            v-for="position in [0, 1, 2, 3]"
            :key="position"
            :disabled="!creatures.data.value?.find((pet) => pet.partyPosition === position)"
            @click="
              router.push('/companions/' + creatures.data.value?.find((pet) => pet.partyPosition === position)?.id)
            "
          >
            <small>{{ positionName(position) }}</small><strong>{{
              creatures.data.value?.find((pet) => pet.partyPosition === position)?.name ?? '空位'
            }}</strong>
          </button>
        </div>
        <h2>随身 {{ shown.length }} / {{ capacity }}</h2></template
      >
      <template v-else
        ><p>仓库 {{ shown.length }} / 30</p>
        <AppNotice v-if="!atCenter">前往伙伴中心后可存入或取出伙伴。</AppNotice>
      </template>
      <article v-for="pet in shown" :key="pet.id" class="row">
        <button class="pet-link" @click="router.push('/companions/' + pet.id)">
          <CreaturePortrait
            :source="encyclopedia.data.value?.find((entry) => entry.species === pet.species)?.image"
            :name="pet.name"
          />
          <span class="pet-description"
            ><strong>{{ pet.name }} <IonIcon v-if="pet.locked" :icon="lockClosedOutline" aria-label="已锁定" /></strong
            ><small>Lv.{{ pet.level }} · {{ pet.element }} · {{ positionName(pet.partyPosition) }}</small
            ><small>{{ pet.ability }} · {{ pet.abilitySlot === 'H' ? '隐藏' : '普通' }}</small></span
          >
          <IonIcon :icon="chevronForwardOutline" />
        </button>
        <label v-if="pet.partyPosition >= 4 && !pet.locked" class="release-choice"
          ><input
            v-model="selected"
            :aria-label="'选择放生' + pet.name"
            :value="pet.id"
            type="checkbox"
          />选择放生</label
        >
      </article>
      <p v-if="!shown.length" class="empty">暂无伙伴</p>
      <IonButton v-if="selected.length" color="danger" expand="block" fill="outline" @click="confirmRelease">
        放生所选（{{ selected.length }}）
      </IonButton>
    </template>
    <ReleaseSheet v-model="releasing" @released="selected = []" />
  </AppPage>
</template>
<style scoped>
.comparison-scroll {
  overflow-x: auto;
}

.comparison-scroll table {
  width: 100%;
  border-collapse: collapse;
}

.encyclopedia-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.encyclopedia-filters {
  display: grid;
  grid-template-columns: 1.4fr 1fr 1fr;
  gap: 8px;
  margin-bottom: 12px;
}

.encyclopedia-filters .form-field {
  margin: 0;
  gap: 4px;
  font-size: 12px;
}

.encyclopedia-card {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 12px;
  min-height: 72px;
  padding: 10px 0;
  border: 0;
  border-bottom: 1px solid var(--game-border);
  background: transparent;
  color: var(--ion-text-color);
  text-align: left;
}

.encyclopedia-card span {
  flex: 1;
  min-width: 0;
}

.encyclopedia-card small {
  display: block;
  margin-top: 5px;
}

@media (max-width: 360px) {
  .encyclopedia-filters {
    grid-template-columns: 1fr 1fr;
  }

  .encyclopedia-filters .form-field:first-child {
    grid-column: 1 / -1;
  }
}

.comparison-scroll th,
.comparison-scroll td {
  padding: 10px;
  border-bottom: 1px solid var(--game-border);
  text-align: left;
  white-space: nowrap;
}

.formation {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.formation button {
  display: grid;
  gap: 8px;
  padding: 12px;
  min-height: 80px;
  border: 1px solid var(--game-border);
  border-radius: 8px;
  background: var(--game-surface);
  color: var(--ion-text-color);
  text-align: left;
}

.pet-link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  border: 0;
  padding: 0;
  min-height: 70px;
  background: transparent;
  color: var(--ion-text-color);
  text-align: left;
  gap: 12px;
}

.pet-link small {
  display: block;
  margin-top: 6px;
}

.pet-description {
  flex: 1;
  min-width: 0;
}

.release-choice {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  font-size: 13px;
  color: var(--game-muted);
}
</style>
